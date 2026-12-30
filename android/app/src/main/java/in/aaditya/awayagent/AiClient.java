package in.aaditya.awayagent;

import org.json.JSONObject;
import java.net.URL;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import javax.net.ssl.HttpsURLConnection;

final class AiClient {
    static boolean validUrl(String url) {
        try {
            URI u = new URI(url);
            return "https".equals(u.getScheme()) && u.getHost() != null &&
                u.getUserInfo() == null && u.getQuery() == null && u.getFragment() == null &&
                "/reply".equals(u.getPath());
        } catch (Exception e) { return false; }
    }

    static String generate(State.Session s, String text) throws Exception {
        if (!s.cloud) return LocalReplies.reply(text);
        if (!validUrl(s.url)) throw new Exception("Use an HTTPS /reply endpoint");
        HttpsURLConnection c = (HttpsURLConnection)new URL(s.url).openConnection();
        try {
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(8000);
            c.setReadTimeout(22000);
            c.setRequestMethod("POST");
            c.setRequestProperty("Authorization", "Bearer " + s.token);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setDoOutput(true);
            // No contact name, number, notification ID, or chat history is uploaded.
            byte[] body = new JSONObject().put("message", text).toString().getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(body.length);
            try (java.io.OutputStream out = c.getOutputStream()) { out.write(body); }
            if (c.getResponseCode() != 200) throw new Exception("Backend unavailable");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[1024]; int n;
                while ((n=in.read(buf))!=-1) {
                    if (bytes.size()+n>4096) throw new Exception("Response too large");
                    bytes.write(buf,0,n);
                }
            }
            JSONObject result = new JSONObject(bytes.toString(StandardCharsets.UTF_8.name()));
            if (!"reply".equals(result.optString("action"))) return null;
            String reply = result.optString("reply","").trim();
            if (reply.isEmpty() || reply.length()>240 || reply.matches("(?is).*https?://.*")) return null;
            return reply;
        } finally { c.disconnect(); }
    }
}
