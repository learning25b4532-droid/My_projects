package in.aaditya.awayagent;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import java.util.HashSet;
import java.util.Set;
import java.util.Locale;

public final class MainActivity extends Activity {
    private final int BG=Color.rgb(244,247,246), TEXT=Color.rgb(20,41,37), MUTED=Color.rgb(79,103,96),
            GREEN=Color.rgb(22,107,89), WHITE=Color.WHITE, RED=Color.rgb(145,46,46);
    private LinearLayout root, draftPanel, settingsPanel;
    private TextView status, mode, access, draftText, remaining;
    private EditText contacts, endpoint, token;
    private CheckBox cloud, consent;
    private Spinner duration;
    private Button review, auto, stop, bind, send, discard;
    private final Handler handler=new Handler();
    private final Runnable pulse=new Runnable() {
        @Override public void run() { refresh(); handler.postDelayed(this,750); }
    };

    int dp(float v) { return (int)(getResources().getDisplayMetrics().density*v+.5f); }
    GradientDrawable rounded(int c,int radius) {
        GradientDrawable g=new GradientDrawable(); g.setColor(c); g.setCornerRadius(dp(radius)); return g;
    }
    LinearLayout vertical() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    TextView text(String val,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(val); t.setTextSize(size); t.setTextColor(color);
        if(bold) t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        t.setLineSpacing(dp(2),1); return t;
    }
    void add(LinearLayout p,View v,int margin) {
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(margin); p.addView(v,lp);
    }
    LinearLayout panel(LinearLayout p) {
        LinearLayout l=vertical(); l.setPadding(dp(18),dp(18),dp(18),dp(18));
        l.setBackground(rounded(WHITE,18)); add(p,l,14); return l;
    }
    Button button(String label,int bg,int fg) {
        Button b=new Button(this); b.setText(label); b.setTextColor(fg); b.setTextSize(14);
        b.setAllCaps(false); b.setMinHeight(dp(48)); b.setPadding(dp(12),dp(6),dp(12),dp(6));
        b.setBackground(rounded(bg,12)); return b;
    }
    EditText field(String hint,boolean multiline) {
        EditText e=new EditText(this); e.setHint(hint); e.setTextColor(TEXT); e.setHintTextColor(MUTED);
        e.setTextSize(15); e.setPadding(dp(12),dp(10),dp(12),dp(10)); e.setBackground(rounded(BG,10));
        if(multiline) { e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE); e.setMinLines(3); e.setMaxLines(7); }
        else { e.setSingleLine(true); e.setInputType(InputType.TYPE_CLASS_TEXT); }
        return e;
    }
    void toast(String s) { Toast.makeText(this,s,Toast.LENGTH_LONG).show(); }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);
        ScrollView sc=new ScrollView(this); sc.setFillViewport(true); sc.setBackgroundColor(BG);
        root=vertical(); root.setPadding(dp(18),dp(22),dp(18),dp(24)); sc.addView(root); setContentView(sc);
        sc.setOnApplyWindowInsetsListener((v,insets)-> {
            v.setPadding(0,insets.getSystemWindowInsetTop(),0,insets.getSystemWindowInsetBottom());
            return insets;
        });
        add(root,text("Away Agent",32,TEXT,true),0);
        add(root,text("Your personal WhatsApp reply assistant",15,MUTED,false),2);

        LinearLayout live=panel(root);
        mode=text("OFF",25,GREEN,true); add(live,mode,0);
        remaining=text("No active session",14,MUTED,false); add(live,remaining,3);
        status=text(State.status,15,TEXT,false); add(live,status,12);
        stop=button("Stop session",RED,WHITE); add(live,stop,12);
        stop.setOnClickListener(v->{State.stop("Stopped. No new replies or uploads.");refresh();});

        LinearLayout permissions=panel(root);
        add(permissions,text("Notification access",19,TEXT,true),0);
        access=text("",14,MUTED,false); add(permissions,access,6);
        Button grant=button("Open notification access settings",BG,GREEN);
        add(permissions,grant,10);
        grant.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));

        settingsPanel=panel(root);
        add(settingsPanel,text("Allowed contacts",19,TEXT,true),0);
        add(settingsPanel,text("One unique WhatsApp display name per line, exactly as shown in its notifications. Use consenting contacts only. Groups and unknown formats are skipped.",14,MUTED,false),6);
        contacts=field("Example: Rahul Sharma",true);
        contacts.setText(State.prefs(this).getString("names","")); add(settingsPanel,contacts,10);
        add(settingsPanel,text("Away duration",16,TEXT,true),14);
        duration=new Spinner(this);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"1 hour","4 hours","8 hours"});
        duration.setAdapter(adapter); add(settingsPanel,duration,4);
        add(settingsPanel,text("AI connection",19,TEXT,true),16);
        cloud=new CheckBox(this); cloud.setText("Use cloud AI backend (optional)"); cloud.setTextColor(TEXT);
        add(settingsPanel,cloud,4);
        endpoint=field("https://your-backend.example/reply",false);
        endpoint.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        endpoint.setText(State.prefs(this).getString("url","")); add(settingsPanel,endpoint,6);
        token=field("Private backend token (not OpenAI key)",false);
        token.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD); add(settingsPanel,token,6);
        consent=new CheckBox(this); consent.setText("I have informed these contacts and consent to sending eligible message text to my AI provider."); consent.setTextColor(TEXT);
        add(settingsPanel,consent,6);
        cloud.setOnCheckedChangeListener((b,on)->{endpoint.setEnabled(on);token.setEnabled(on);consent.setEnabled(on);});
        endpoint.setEnabled(false);token.setEnabled(false);consent.setEnabled(false);
        add(settingsPanel,text("Local mode uses a small offline intent classifier to select fixed replies. Cloud mode requires your own backend.",14,MUTED,false),8);

        review=button("Start review session",GREEN,WHITE); add(root,review,16);
        review.setOnClickListener(v->start(false));
        auto=button("Start automatic session",Color.rgb(218,239,232),GREEN); add(root,auto,9);
        auto.setOnClickListener(v->validateAndConfirmAuto());
        add(root,text("Automatic replies are not an official personal WhatsApp feature and may violate WhatsApp rules. Review mode is recommended.",13,MUTED,false),8);

        draftPanel=panel(root);
        add(draftPanel,text("Review draft",20,TEXT,true),0);
        draftText=text("",15,TEXT,false); add(draftPanel,draftText,10);
        bind=button("Verify this chat for future automatic replies",BG,GREEN); add(draftPanel,bind,12);
        bind.setOnClickListener(v->{
            State.Draft d=State.draft;
            if(d==null)return;
            new AlertDialog.Builder(this).setTitle("Verify this individual chat?")
                .setMessage("Confirm that "+d.sender+" is the correct consenting contact, then inspect the original WhatsApp conversation. Chat identity can change after app updates.")
                .setNegativeButton("Cancel",null).setPositiveButton("Verify",(a,b)->{
                    if(WhatsAppListener.instance!=null)WhatsAppListener.instance.trustDraft();refresh();
                }).show();
        });
        send=button("Send this draft",GREEN,WHITE); add(draftPanel,send,8);
        send.setOnClickListener(v->{if(WhatsAppListener.instance!=null) WhatsAppListener.instance.send(State.draft);refresh();});
        discard=button("Discard",BG,TEXT); add(draftPanel,discard,8);
        discard.setOnClickListener(v->{State.draft=null;State.status="Draft discarded.";refresh();});

        Button forget=button("Forget verified chat identities",BG,RED); add(root,forget,12);
        forget.setOnClickListener(v->{
            State.stop("Verified chat identities cleared.");
            android.content.SharedPreferences.Editor e=State.prefs(this).edit();
            for(String k:State.prefs(this).getAll().keySet()) if(k.startsWith("trusted."))e.remove(k);
            e.apply();refresh();
        });
        add(root,text("No WhatsApp password, QR pairing, contacts permission or Accessibility access. Incoming content is not saved to disk by this app.",13,MUTED,false),12);
        refresh();
    }

    private boolean accessGranted() {
        NotificationManager nm=getSystemService(NotificationManager.class);
        return nm!=null && nm.isNotificationListenerAccessGranted(new ComponentName(this,WhatsAppListener.class));
    }
    private String validate() {
        if(State.active()!=null)return "Stop the active session first.";
        if(!accessGranted() || !State.listenerConnected) return "Enable notification access, then wait for the listener to connect.";
        Set<String> names=new HashSet<>();
        for(String n:contacts.getText().toString().split("\\r?\\n")) if(!n.trim().isEmpty())names.add(n.trim());
        if(names.isEmpty() || names.size()>10)return "Enter 1–10 exact, unique contact names.";
        if(cloud.isChecked()) {
            if(!consent.isChecked())return "Confirm permission to send eligible message text to your provider.";
            if(!AiClient.validUrl(endpoint.getText().toString().trim()))return "Enter an HTTPS URL ending in /reply.";
            if(token.getText().toString().trim().length()<32)return "Enter your private backend token (at least 32 characters).";
        }
        return null;
    }
    private void validateAndConfirmAuto() {
        String error=validate();
        if(error!=null){toast(error);return;}
        new AlertDialog.Builder(this).setTitle("Enable automatic sending?")
            .setMessage("Personal WhatsApp automation can violate its rules and risk restrictions or account bans. Only previously verified chats can receive automatic replies. Test review mode with a consenting contact first. No message can be unsent by this agent.")
            .setNegativeButton("Cancel",null).setPositiveButton("I accept — start",(a,b)->start(true)).show();
    }
    private void start(boolean automatic) {
        String error=validate();
        if(error!=null){toast(error);return;}
        String names=contacts.getText().toString();
        String url=endpoint.getText().toString().trim();
        int hours=new int[]{1,4,8}[duration.getSelectedItemPosition()];
        State.prefs(this).edit().putString("names",names).putString("url",url).apply();
        State.draft=null;
        State.session=new State.Session(hours*3600000L,automatic,cloud.isChecked(),names,url,token.getText().toString().trim());
        State.status="Waiting for a new eligible WhatsApp message.";
        refresh();
    }

    private void refresh() {
        if(mode==null)return;
        if(State.session!=null && State.active()==null)State.stop("Away session expired. Agent is off.");
        State.Session s=State.active();
        boolean running=s!=null;
        boolean granted=accessGranted();
        if(running && !granted){State.stop("Notification access revoked. Agent is off.");s=null;running=false;}
        mode.setText(!running?"OFF":s.auto?"AUTO ACTIVE":"REVIEW ACTIVE");
        mode.setTextColor(running?GREEN:MUTED);
        if(running) {
            long left=Math.max(0,Math.min(s.end-System.currentTimeMillis(),s.elapsedEnd-android.os.SystemClock.elapsedRealtime()));
            remaining.setText(String.format(Locale.US,"%02d h %02d m remaining · %s",left/3600000,(left/60000)%60,s.cloud?"AI backend":"offline assistant"));
        } else remaining.setText("No active session");
        status.setText(State.status);
        access.setText(granted && State.listenerConnected?"Connected":granted?"Granted; waiting for Android to connect":"Not granted");
        stop.setEnabled(running); review.setEnabled(!running);auto.setEnabled(!running);
        contacts.setEnabled(!running);duration.setEnabled(!running);cloud.setEnabled(!running);
        endpoint.setEnabled(!running&&cloud.isChecked());token.setEnabled(!running&&cloud.isChecked());consent.setEnabled(!running&&cloud.isChecked());
        State.Draft d=State.draft;
        boolean show=running && d!=null && d.session==s;
        draftPanel.setVisibility(show?View.VISIBLE:View.GONE);
        if(show)draftText.setText("From: "+d.sender+"\n\nMessage: "+d.text+"\n\nReply: "+d.response);
    }
    @Override protected void onResume(){super.onResume();handler.removeCallbacks(pulse);handler.post(pulse);}
    @Override protected void onPause(){handler.removeCallbacks(pulse);super.onPause();}
}
