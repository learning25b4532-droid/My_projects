package in.aaditya.awayagent;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Set;

final class State {
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("away", Context.MODE_PRIVATE); }
    // Sessions are RAM-only: a process restart or reboot always disables the agent.
    static volatile Session session;
    static volatile Draft draft;
    static volatile String status = "Agent is off.";
    static volatile boolean listenerConnected;
    static final String PREFIX = "Aaditya's AI assistant: ";
    static final String DEMO_REPLY = "Aaditya is away right now. He can read your message when he's back.";

    static final class Session {
        final long start, end, elapsedEnd;
        final boolean auto, cloud;
        final Set<String> allowed;
        final String url, token;
        Session(long durationMs, boolean auto, boolean cloud, String names, String url, String token) {
            start = System.currentTimeMillis();
            end = start + durationMs;
            elapsedEnd = android.os.SystemClock.elapsedRealtime() + durationMs;
            this.auto = auto;
            this.cloud = cloud;
            allowed = new HashSet<>();
            for (String n : names.split("\\r?\\n")) {
                if (!n.trim().isEmpty()) allowed.add(n.trim());
            }
            this.url = url;
            this.token = token;
        }
        boolean alive() {
            return System.currentTimeMillis() >= start &&
                System.currentTimeMillis() < end &&
                android.os.SystemClock.elapsedRealtime() < elapsedEnd;
        }
    }

    static Session active() {
        Session s = session;
        return s != null && s.alive() ? s : null;
    }

    static void stop(String reason) {
        session = null;
        draft = null;
        status = reason;
    }
    static final class Draft {
        final Session session;
        final String key, fingerprint, sender, text, response;
        Draft(Session s, String key, String fingerprint, String sender, String text, String response) {
            session=s; this.key=key; this.fingerprint=fingerprint; this.sender=sender; this.text=text; this.response=response;
        }
    }
}
