package in.aaditya.awayagent;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import androidx.core.app.NotificationCompat;
import androidx.core.app.Person;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

public final class WhatsAppListener extends NotificationListenerService {
    static final String PACKAGE = "com.whatsapp";
    static volatile WhatsAppListener instance;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Set<String> seen = new HashSet<>();
    private final HashMap<String,Long> lastContact = new HashMap<>();
    private long lastAttempt;
    private int attempts;
    private State.Session countedSession;
    private boolean busy;

    @Override public void onListenerConnected() {
        instance=this;
        State.listenerConnected=true;
        State.status="Notification access is ready. Start a session in Away Agent.";
    }
    @Override public void onListenerDisconnected() {
        instance=null;
        State.listenerConnected=false;
        State.stop("Notification access disconnected. Session stopped.");
    }
    @Override public void onDestroy() {
        instance=null;
        State.listenerConnected=false;
        State.stop("Listener stopped. Start a new session.");
        worker.shutdownNow();
        super.onDestroy();
    }

    private static String str(CharSequence s) { return s==null?"":s.toString().trim(); }

    private static String digest(String text) {
        try {
            byte[] b=MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder s=new StringBuilder();
            for(byte v:b) s.append(String.format("%02x", v & 0xff));
            return s.toString();
        } catch(Exception e) { throw new IllegalStateException(e); }
    }

    private static final class Incoming {
        String key, identity, fingerprint, sender, text;
        Notification.Action action;
        RemoteInput input;
    }

    // Only exact, allowlisted direct-chat notifications. Unknown formats are skipped.
    private Incoming parse(StatusBarNotification sbn, State.Session s) {
        if (sbn==null || !PACKAGE.equals(sbn.getPackageName()) || sbn.getPostTime()<s.start) return null;
        Notification n=sbn.getNotification();
        if(n==null || n.extras==null || (n.flags & Notification.FLAG_GROUP_SUMMARY)!=0) return null;
        String title=str(n.extras.getCharSequence(Notification.EXTRA_TITLE));
        if(!s.allowed.contains(title)) return null;
        NotificationCompat.MessagingStyle style=NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n);
        if(style==null || style.isGroupConversation()) return null;
        String conv=str(style.getConversationTitle());
        if(!conv.isEmpty() && !title.equals(conv)) return null;
        List<NotificationCompat.MessagingStyle.Message> messages=style.getMessages();
        if(messages==null || messages.isEmpty()) return null;
        NotificationCompat.MessagingStyle.Message m=messages.get(messages.size()-1);
        Person sender=m.getPerson();
        if(sender==null || !title.equals(str(sender.getName()))) return null;
        Person user=style.getUser();
        if(user!=null && (title.equals(str(user.getName())) ||
                (sender.getKey()!=null && sender.getKey().equals(user.getKey())))) return null;
        if(m.getDataMimeType()!=null || m.getDataUri()!=null || m.getTimestamp()<s.start-2000 ||
                m.getTimestamp()>System.currentTimeMillis()+60000) return null;
        String body=str(m.getText());
        if(body.isEmpty()) return null;
        // If the list contains a different sender, disallow it as a possible group chat.
        for(NotificationCompat.MessagingStyle.Message h: messages) {
            Person p=h.getPerson();
            if(p!=null && !title.equals(str(p.getName())) &&
                    (user==null || !str(user.getName()).equals(str(p.getName())))) return null;
        }
        Notification.Action reply=null;
        RemoteInput input=null;
        if(n.actions==null) return null;
        for(Notification.Action a:n.actions) {
            if(a.actionIntent==null || !PACKAGE.equals(a.actionIntent.getCreatorPackage())) continue;
            RemoteInput[] inputs=a.getRemoteInputs();
            if(inputs==null || inputs.length!=1 || !inputs[0].getAllowFreeFormInput()) continue;
            int semantic=a.getSemanticAction();
            if(semantic!=Notification.Action.SEMANTIC_ACTION_REPLY &&
                    semantic!=Notification.Action.SEMANTIC_ACTION_NONE) continue;
            if(reply!=null) return null; // ambiguous
            if(android.os.Build.VERSION.SDK_INT>=31 && a.isAuthenticationRequired()) continue;
            reply=a; input=inputs[0];
        }
        if(reply==null) return null;
        // Bind to available conversation metadata; never use arbitrary reply intents.
        String stable=n.getShortcutId();
        if(stable==null || stable.isEmpty()) stable=sender.getKey();
        if(stable==null || stable.isEmpty()) stable=sender.getUri();
        if(stable==null || stable.isEmpty()) stable=sbn.getKey();
        Incoming msg=new Incoming();
        msg.key=sbn.getKey();
        msg.identity=digest(title+"|"+stable);
        msg.fingerprint=digest(msg.identity+"|"+m.getTimestamp()+"|"+body);
        msg.sender=title; msg.text=body; msg.action=reply; msg.input=input;
        return msg;
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        State.Session s=State.active();
        if(s==null || !State.listenerConnected || !PACKAGE.equals(sbn.getPackageName())) return;
        try {
            Incoming msg=parse(sbn,s);
            if(msg==null) return;
            if(countedSession!=s) {
                countedSession=s; seen.clear(); attempts=0; State.draft=null;
            }
            if(busy || State.draft!=null || attempts>=10 || seen.contains(msg.fingerprint)) return;
            if(seen.size()>=100) return;
            if(Safety.sensitive(msg.text)) {
                seen.add(msg.fingerprint);
                State.status="A selected chat may need attention. No reply or upload.";
                return;
            }
            if(s.auto && !msg.identity.equals(State.prefs(this).getString("trusted."+digest(msg.sender),""))) {
                State.status="Unverified chat skipped. Bind it in review mode first.";
                return;
            }
            long now=android.os.SystemClock.elapsedRealtime();
            if(lastAttempt!=0 && now-lastAttempt<30000) return;
            Long last=lastContact.get(msg.identity);
            if(last!=null && now-last<20*60*1000L) return;
            if(lastContact.size()>1000) lastContact.clear();
            seen.add(msg.fingerprint); attempts++; lastAttempt=now; lastContact.put(msg.identity,now);
            busy=true;
            State.status=s.cloud?"Generating a safe response…":"Classifying message locally…";
            worker.execute(() -> {
                String answer=null; boolean failed=false;
                try { if(State.active()==s) answer=AiClient.generate(s,msg.text); } catch(Exception e) { failed=true; }
                final String result=answer; final boolean error=failed;
                main.post(() -> {
                    busy=false;
                    if(State.active()!=s || !State.listenerConnected) return;
                    if(error) { State.status="Backend failed. Nothing sent."; return; }
                    if(result==null) { State.status="Message needs your attention. Nothing sent."; return; }
                    if(findCurrent(s,msg.key,msg.fingerprint)==null) { State.status="Notification changed; reply discarded."; return; }
                    State.Draft d=new State.Draft(s,msg.key,msg.fingerprint,msg.sender,msg.text,State.PREFIX+result);
                    if(s.auto) send(d); else {
                        State.draft=d; State.status="Draft ready — review before sending.";
                    }
                });
            });
        } catch(RuntimeException ignored) {
            State.status="Notification format unsupported. Nothing sent.";
        }
    }

    private Incoming findCurrent(State.Session s, String key, String fingerprint) {
        if(State.active()!=s || !State.listenerConnected) return null;
        try {
            StatusBarNotification[] items=getActiveNotifications(new String[]{key});
            if(items==null) return null;
            for(StatusBarNotification item:items) {
                Incoming m=parse(item,s);
                if(m!=null && key.equals(m.key) && fingerprint.equals(m.fingerprint)) return m;
            }
        } catch(RuntimeException ignored) {}
        return null;
    }

    void trustDraft() {
        State.Draft d=State.draft;
        if(d==null || d.session.auto) return;
        Incoming m=findCurrent(d.session,d.key,d.fingerprint);
        if(m==null) { State.status="Draft expired; cannot bind chat."; State.draft=null; return; }
        State.prefs(this).edit().putString("trusted."+digest(m.sender),m.identity).apply();
        State.status="Verified chat saved. You can enable auto mode in a new session.";
    }

    void send(State.Draft d) {
        if(d==null) return;
        if(State.draft==d) State.draft=null;
        Incoming m=findCurrent(d.session,d.key,d.fingerprint);
        if(m==null) { State.status="Notification changed; nothing sent."; return; }
        if(d.session.auto && !m.identity.equals(State.prefs(this).getString("trusted."+digest(m.sender),""))) {
            State.status="Chat no longer verified; nothing sent."; return;
        }
        if(Safety.sensitive(m.text)) { State.status="Sensitive message skipped."; return; }
        try {
            Intent intent=new Intent();
            Bundle result=new Bundle();
            result.putCharSequence(m.input.getResultKey(),d.response);
            RemoteInput.addResultsToIntent(new RemoteInput[]{m.input},intent,result);
            RemoteInput.setResultsSource(intent,RemoteInput.SOURCE_FREE_FORM_INPUT);
            m.action.actionIntent.send(this,0,intent);
            State.status="Reply submitted to WhatsApp. Verify delivery in the original chat.";
        } catch(PendingIntent.CanceledException | RuntimeException e) {
            State.status="WhatsApp rejected the reply action. Nothing retried.";
        }
    }
}
