package dev.victorious.dreamos.home;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.*;
import android.net.Uri;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.security.MessageDigest;
import java.util.*;
import static dev.victorious.dreamos.home.FleetPolicy.State;
import java.io.IOException;
import dev.victorious.tools.Export;
import dev.victorious.tools.Theme;

final class Fleet {
    private static final String[][] APPS={
        {"ShizukuV","com.victorious.shizukuv","ShizukuV","Start manually with guest ADB or Magisk. Only compatible clients can connect. Approve each app separately."},
        {"VictorFiles","ai.victorious.filemanager.debug","VictorFiles","Files, archives and APK tools. Grant access only to the folders you need."},
        {"VictorGPS","com.victorious.gps","victorgps","Mock location for app testing. After installing, choose it in Developer options → Select mock location app. Every app in this guest sees the mock location while it runs, and apps can detect it."},
        {"VictorSuite","com.termux","VictorSuite","Terminal and Linux tools. Shares its package ID with Termux. Keep an existing Termux installation if you need its data."},
        {"VictorRoot","com.victorious.victorroot","VictorRoot","Optional diagnostics for root manager apps. Superuser decisions remain in the installed provider."},
        {"VictorSMS","com.victorious.sms","victorsms","SMS, MMS and phone app. Make it the default SMS and phone app under Default apps. Text messages and calls need a guest with telephony; many virtual guests have none."},
        {"VictoriousKeyboard","com.victorious.keyboard.debug","Victorious-Keyboard","Keyboard with encrypted clipboard and developer row. After installing, turn it on and choose it under Default apps → Keyboard."},
        {"Victorious Browser","com.victorious.browser","victorious-browser","Browser with web interception tools. No release build exists yet. Once installed, choose it under Default apps → Browser."},
        {"VictorLaunch","com.victorious.launch","victorlaunch","Alternative home launcher. DreamOS stays the default home screen unless you choose VictorLaunch in Home app."},
        {"DroidCommand AI","ai.droidcommand.app","droidcommand-AI","Optional device assistant. Set up permissions inside this guest."},
        {"Victorious Mesh","com.victorious.mesh","victorious-mesh","Optional guest network client."}
    };
    private final Home h;
    private final Export exporter;
    Fleet(Home h,Export exporter){this.h=h;this.exporter=exporter;}
    private final Map<String,String[]> records=new HashMap<>();
    private boolean ready;
    private void load(){
        records.clear();
        ready=false;
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(
                h.getAssets().open("dreamos/catalog.txt"),java.nio.charset.StandardCharsets.UTF_8))){
            String line;
            while((line=reader.readLine())!=null){
                String[] f=line.split("\\|",-1);
                if(f.length!=5||Long.parseLong(f[2])<=0||!f[4].matches("[0-9a-f]{64}"))return;
                if(records.put(f[1],f)!=null)return;
            }
            for(String[] app:APPS){
                if(bundled(app)){
                    String[] record=records.get(app[1]);
                    if(record==null||!record[0].equals(app[0]))return;
                }
            }
            ready=true;
        }catch(IOException|NumberFormatException ignored){}
    }
    private boolean bundled(String[] app){
        return app[0].equals("ShizukuV")||app[0].equals("VictorFiles")||app[0].equals("VictorGPS")
            ||app[0].equals("VictorSMS")||app[0].equals("VictoriousKeyboard")
            ||("ROOTED".equals(Edition.NAME)&&(app[0].equals("VictorSuite")||app[0].equals("VictorRoot")));
    }
    private static String signer(SigningInfo signing){
        if(signing==null||signing.hasMultipleSigners())return null;
        Signature[] certs=signing.getApkContentsSigners();
        if(certs==null||certs.length!=1)return null;
        try{
            byte[] hash=MessageDigest.getInstance("SHA-256").digest(certs[0].toByteArray());
            StringBuilder text=new StringBuilder();
            for(byte b:hash)text.append(String.format(Locale.ROOT,"%02x",b&255));
            return text.toString();
        }catch(java.security.NoSuchAlgorithmException e){return null;}
    }
    private final class Status {
        State state=State.UNKNOWN;
        String local="Not detected",included="",certificate="";
        boolean installed,disabled;
        Status(String[] app){
            if(!ready)return;
            String[] file=records.get(app[1]);
            if(file!=null)included=file[3]+" ("+file[2]+")";
            String digest=null;
            long code=0;
            try{
                PackageInfo info=h.getPackageManager().getPackageInfo(app[1],
                    PackageManager.GET_SIGNING_CERTIFICATES|PackageManager.MATCH_DISABLED_COMPONENTS);
                installed=true;
                code=info.getLongVersionCode();
                disabled=info.applicationInfo==null||!info.applicationInfo.enabled||
                    (info.applicationInfo.flags&ApplicationInfo.FLAG_SUSPENDED)!=0;
                digest=signer(info.signingInfo);
                local=info.versionName+" ("+code+")"+(disabled?" · Disabled or suspended":"");
            }catch(PackageManager.NameNotFoundException e){
                installed=false;
            }catch(SecurityException e){local="Android blocked this check";return;}
            state=FleetPolicy.compare(file==null?null:file[4],file==null?0:Long.parseLong(file[2]),
                                      installed,digest,code);
            if(file!=null&&installed)certificate=digest==null?"Unknown":file[4].equals(digest)?"Matches included APK":"Different";
        }
    }
    private String bridge(Status s){
        return BridgePolicy.status(s.state,s.disabled,BridgeProvider.connected());
    }
    private void watchBridge(LinearLayout item,Status s){
        TextView label=h.label(item,bridge(s),13,Home.DIM);
        label.post(new Runnable(){
            public void run(){
                if(!label.isAttachedToWindow())return;
                String text=bridge(s);
                if(!text.contentEquals(label.getText()))label.setText(text);
                label.postDelayed(this,1500);
            }
        });
    }
    void show(){
        load();
        ScrollView scroll=new ScrollView(h);
        LinearLayout list=new LinearLayout(h);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad=Math.round(16*h.getResources().getDisplayMetrics().density);
        list.setPadding(pad,pad,pad,pad);
        scroll.addView(list);
        AlertDialog dialog=dev.victorious.tools.Theme.dialog(h).setTitle("Fleet Manager").setView(scroll)
            .setNegativeButton("Close",null).create();
        h.label(list,ready?"Compared with this offline bundle":"Bundle metadata unavailable. APK exports disabled.",14,Home.DIM);
        java.util.List<State> states=new java.util.ArrayList<>();
        TextView totals=ready?h.label(list,"",14,Home.MINT):null;
        for(String[] app:APPS){
            if("VictorRoot".equals(app[0])&&!"ROOTED".equals(Edition.NAME))continue;
            Status s=new Status(app);
            states.add(s.state);
            LinearLayout item=h.panel(list);
            LinearLayout head=new LinearLayout(h);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView name=new TextView(h);
            name.setText(app[0]);name.setTextSize(17);name.setTextColor(Home.WHITE);
            head.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            String pillText=FleetPolicy.pill(s.state)+(s.disabled&&s.installed?" · DISABLED":"");
            head.addView(Theme.pill(h,pillText,pillColor(s.state,s.disabled)));
            item.addView(head);
            int color=s.state==State.DIFFERENT||s.state==State.UNKNOWN?0xffffbc88:Home.MINT;
            h.label(item,s.state.label+(s.disabled?" · Disabled":""),
                    14,color);
            if(s.installed)h.label(item,s.local,13,Home.DIM);
            if("ShizukuV".equals(app[0]))watchBridge(item,s);
            item.setOnClickListener(v->{dialog.dismiss();select(app);});
            item.setFocusable(true);
        }
        if(totals!=null)totals.setText(FleetPolicy.summary(states.toArray(new State[0])));
        dev.victorious.tools.Theme.show(dialog);
    }
    static int pillColor(State s,boolean disabled){
        if(disabled&&"INSTALLED".equals(FleetPolicy.pill(s)))return Theme.WARN;
        switch(FleetPolicy.pillKind(s)){
            case "ok":return Theme.OK;
            case "update":return Theme.MAGENTA;
            case "missing":return Theme.CYAN;
            case "dim":return Theme.DIM;
            default:return Theme.WARN;
        }
    }
    /** Opens the Fleet Manager entry for a package, used by Default apps for missing apps. */
    void offer(String id){
        load();
        for(String[] app:APPS)if(app[1].equals(id)){select(app);return;}
        show();
    }
    /** Read-only fleet state for the Bug Test: rows of {status, name, detail}. */
    java.util.List<String[]> snapshot(){
        load();
        java.util.List<String[]> out=new java.util.ArrayList<>();
        if(!ready)out.add(new String[]{"WARN","Bundle metadata","unavailable; APK exports disabled"});
        for(String[] app:APPS){
            if("VictorRoot".equals(app[0])&&!"ROOTED".equals(Edition.NAME))continue;
            Status s=new Status(app);
            String st;
            switch(s.state){
                case SAME:case AHEAD:st="OK";break;
                case DIFFERENT:case UNKNOWN:st=s.installed?"FAIL":"WARN";break;
                case UPDATE:st="WARN";break;
                default:st="INFO";
            }
            String detail=s.state.label+(s.installed?" · installed "+s.local:" · not installed");
            if(!s.certificate.isEmpty())detail+=" · signer "+s.certificate.toLowerCase(Locale.ROOT);
            if("ShizukuV".equals(app[0]))detail+=" · "+bridge(s);
            out.add(new String[]{st,app[0],detail});
        }
        return out;
    }
    private void select(String[] app){
        String id=app[1];
        Status s=new Status(app);
        AlertDialog.Builder dialog=dev.victorious.tools.Theme.dialog(h).setTitle(app[0]).setNegativeButton("Back",(d,w)->show());
        String msg=s.state.label+"\n"+id+"\n\nDevice · "+s.local;
        if(!s.included.isEmpty())msg+="\nIncluded · "+s.included;
        if(!s.certificate.isEmpty())msg+="\nSigning certificate · "+s.certificate;
        if("ShizukuV".equals(app[0]))msg+="\n"+bridge(s);
        msg+="\n\n"+app[3];
        if(s.installed)dialog.setNeutralButton("App info",(d,w)->h.details(id));
        if(s.state==State.DIFFERENT){
            msg+="\n\nKeep your existing app and data. This package ID is signed with a different key. Update through its original source.";
        }else if(s.state==State.UNKNOWN){
            msg+="\n\nDreamOS could not verify this package. No update is offered.";
        }else if(s.state.export){
            msg+="\n\n"+(id.equals("com.termux")?"ARM64 release":"Debug build for testing")+
                    ". Save to Downloads and open the file inside this VM to review installation.";
            dialog.setPositiveButton(s.state==State.UPDATE?"Save update":"Save APK",(d,w)->{
                if(new Status(app).state.export)exporter.save(app[0]+".apk");
                else show();
            });
        }else if(s.state==State.LINK||s.state==State.EXTERNAL){
            msg+="\n\nNo bundled certificate for this edition. Verify the source on GitHub.";
            dialog.setPositiveButton("Releases",(d,w)->h.open(new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://github.com/Victorious93/"+app[2]+"/releases"))));
        }else if(!s.disabled){
            Intent launch=h.getPackageManager().getLaunchIntentForPackage(id);
            if(launch!=null)dialog.setPositiveButton("Open",(d,w)->h.open(launch));
        }
        dev.victorious.tools.Theme.show(dialog.setMessage(msg));
    }
}
