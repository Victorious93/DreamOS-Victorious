package dev.victorious.dreamos.home;

import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.os.StatFs;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.victorious.tools.BugReport;
import dev.victorious.tools.Theme;

/**
 * In-app Bug Test / Self-Check. Reads guest facts only: it never runs su, never changes
 * settings and never sends anything off the device. The report can be copied and pasted.
 */
final class SelfCheck {
    private SelfCheck(){}

    static BugReport run(Home h){
        BugReport r=new BugReport("DreamOS Bug Test · Home 0.5.0 · "+Edition.NAME);
        PackageManager pm=h.getPackageManager();

        r.section("DREAMOS");
        r.add(BugReport.INFO,"Edition",Edition.NAME);
        try{
            PackageInfo me=pm.getPackageInfo(h.getPackageName(),0);
            r.add(BugReport.OK,"DreamOS package",h.getPackageName()+" "+me.versionName+" ("+me.getLongVersionCode()+")");
        }catch(RuntimeException|PackageManager.NameNotFoundException e){
            r.add(BugReport.WARN,"DreamOS package",h.getPackageName());
        }
        String home=h.defaults.current(Defaults.HOME);
        r.add(h.getPackageName().equals(home)?BugReport.OK:BugReport.WARN,"Default home screen",
                home==null?"none picked":home);

        r.section("ANDROID");
        r.add(Build.VERSION.SDK_INT>=35?BugReport.OK:BugReport.WARN,"Android version",
                Build.VERSION.RELEASE+" (API "+Build.VERSION.SDK_INT+")");
        String[] abis=Build.SUPPORTED_ABIS;
        boolean arm64=false;
        if(abis!=null)for(String a:abis)if("arm64-v8a".equals(a))arm64=true;
        r.add(arm64?BugReport.OK:BugReport.WARN,"CPU ABIs",abis==null||abis.length==0?"unknown":String.join(", ",abis));
        r.add(BugReport.INFO,"Device model (as reported)",Build.MANUFACTURER+" "+Build.MODEL);
        r.add(BugReport.INFO,"Build fingerprint",Build.FINGERPRINT);
        List<String> markers=new ArrayList<>();
        String all=((Build.FINGERPRINT==null?"":Build.FINGERPRINT)+" "+Build.HARDWARE+" "+Build.PRODUCT+" "
                +Build.DEVICE+" "+Build.BOARD+" "+Build.MANUFACTURER+" "+Build.BRAND).toLowerCase(Locale.ROOT);
        for(String m:new String[]{"vmos","vphone","virtual"})if(all.contains(m))markers.add(m);
        for(String f:new String[]{"/system/bin/vmos","/system/etc/vmos","/data/vmos"})if(new File(f).exists())markers.add(f);
        r.add(markers.isEmpty()?BugReport.INFO:BugReport.OK,"VMOS markers",
                markers.isEmpty()?"none found in build strings (does not prove it is not VMOS+)":String.join(", ",markers));

        r.section("RESOURCES");
        try{
            ActivityManager am=h.getSystemService(ActivityManager.class);
            ActivityManager.MemoryInfo ram=new ActivityManager.MemoryInfo();
            if(am!=null){
                am.getMemoryInfo(ram);
                r.add(ram.lowMemory?BugReport.WARN:BugReport.OK,"Memory",
                        String.format(Locale.US,"%.2f of %.2f GiB available%s",ram.availMem/1073741824.0,
                        ram.totalMem/1073741824.0,ram.lowMemory?" · low memory":""));
            }else r.add(BugReport.WARN,"Memory","Android did not report memory");
        }catch(RuntimeException e){r.add(BugReport.WARN,"Memory","could not read");}
        try{
            StatFs disk=new StatFs(h.getFilesDir().getPath());
            double free=disk.getAvailableBytes()/1073741824.0;
            r.add(free<1.0?BugReport.WARN:BugReport.OK,"Data storage",
                    String.format(Locale.US,"%.2f of %.2f GiB free",free,disk.getTotalBytes()/1073741824.0));
        }catch(RuntimeException e){r.add(BugReport.WARN,"Data storage","could not read");}

        r.section("GOOGLE AND STORES");
        store(r,pm,"Play Store","com.android.vending",true);
        store(r,pm,"Play Services","com.google.android.gms",true);
        store(r,pm,"Google Services Framework","com.google.android.gsf",true);
        store(r,pm,"Aurora Store","com.aurora.store",false);
        store(r,pm,"F-Droid","org.fdroid.fdroid",false);

        r.section("DEFAULT APPS");
        for(int i=0;i<Defaults.SLOTS;i++){
            String want=h.defaults.wanted(i);
            String now=h.defaults.current(i);
            if(!h.defaults.installed(want))r.add(BugReport.INFO,Defaults.LABELS[i],"wanted "+want+" not installed");
            else if(!h.defaults.available(i))r.add(BugReport.INFO,Defaults.LABELS[i],"not offered by this guest");
            else if(want.equals(now))r.add(BugReport.OK,Defaults.LABELS[i],want+" is default");
            else r.add(BugReport.WARN,Defaults.LABELS[i],"wanted "+want+", now "+(now==null?"none":now));
        }

        r.section("FLEET APPS");
        for(String[] f:h.fleet.snapshot())r.add(f[0],f[1],f[2]);

        r.section("ROOT");
        if("ROOTED".equals(Edition.NAME)){
            // Built at runtime so the Standard DEX never contains the Magisk package (guest/build.sh checks this).
            boolean magisk=installed(pm,new StringBuilder("com.topjohnwu").append(".magisk").toString());
            r.add(magisk?BugReport.OK:BugReport.WARN,"Magisk app",magisk?"installed":"not found (enable the Magisk plugin in VMOS+)");
            boolean su=false;
            for(String p:new String[]{"/system/bin/su","/system/xbin/su","/sbin/su","/su/bin/su"})if(new File(p).exists())su=true;
            r.add(su?BugReport.OK:BugReport.INFO,"su binary",su?"present":"not visible to apps");
            r.add(BugReport.INFO,"Root check","not run here; use Guest root → Check root (asks Magisk)");
        }else{
            r.add(BugReport.INFO,"Root","Standard edition has no root features");
        }

        r.section("NOTE");
        r.add(BugReport.INFO,"Privacy","Local read-only checks. Nothing is uploaded. Review before sharing.");
        return r;
    }

    private static boolean installed(PackageManager pm,String id){
        try{pm.getPackageInfo(id,PackageManager.MATCH_DISABLED_COMPONENTS);return true;}
        catch(PackageManager.NameNotFoundException|RuntimeException e){return false;}
    }

    private static void store(BugReport r,PackageManager pm,String name,String id,boolean google){
        try{
            ApplicationInfo ai=pm.getApplicationInfo(id,PackageManager.MATCH_DISABLED_COMPONENTS);
            boolean on=ai.enabled;
            try{on=on&&!pm.isPackageSuspended(id);}catch(PackageManager.NameNotFoundException|RuntimeException ignored){}
            PackageInfo pi=pm.getPackageInfo(id,PackageManager.MATCH_DISABLED_COMPONENTS);
            r.add(on?BugReport.OK:BugReport.WARN,name,(on?"installed":"disabled or suspended")+" · "+pi.versionName);
        }catch(PackageManager.NameNotFoundException e){
            r.add(google?BugReport.WARN:BugReport.INFO,name,google?"missing (VM settings → Plugins → Google Services)":"not installed");
        }catch(RuntimeException e){
            r.add(BugReport.WARN,name,"could not check");
        }
    }

    static int color(String status){
        switch(status){
            case BugReport.OK:return Theme.OK;
            case BugReport.WARN:return Theme.WARN;
            case BugReport.FAIL:return Theme.FAIL;
            default:return Theme.DIM;
        }
    }

    static void show(Home h){
        BugReport report;
        try{report=run(h);}
        catch(RuntimeException e){
            report=new BugReport("DreamOS Bug Test · "+Edition.NAME);
            report.add(BugReport.FAIL,"Self-check","stopped early: "+e.getClass().getSimpleName());
        }
        final BugReport r=report;
        float d=h.getResources().getDisplayMetrics().density;
        int pad=Math.round(16*d);
        LinearLayout body=new LinearLayout(h);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(pad,pad/2,pad,pad);
        TextView sum=new TextView(h);
        sum.setText(r.summary());sum.setTextColor(r.count(BugReport.FAIL)>0?Theme.FAIL:r.count(BugReport.WARN)>0?Theme.WARN:Theme.OK);
        sum.setTextSize(15);sum.setTypeface(Typeface.DEFAULT_BOLD);
        body.addView(sum);
        for(String[] row:r.rows()){
            if(row[0].equals("#")){
                TextView s=new TextView(h);
                s.setText(row[1]);s.setTextColor(Theme.MAGENTA);s.setTextSize(12);s.setLetterSpacing(0.12f);
                s.setPadding(0,Math.round(12*d),0,Math.round(4*d));
                body.addView(s);
                continue;
            }
            LinearLayout line=new LinearLayout(h);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(Math.round(10*d),Math.round(6*d),Math.round(10*d),Math.round(6*d));
            line.setBackground(Theme.panel(h,Theme.CARD,Theme.LINE));
            TextView badge=Theme.pill(h,row[0],color(row[0]));
            line.addView(badge);
            TextView text=new TextView(h);
            text.setText(row[1]+"\n"+row[2]);text.setTextColor(Theme.TEXT);text.setTextSize(13);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
            lp.setMarginStart(Math.round(10*d));
            line.addView(text,lp);
            LinearLayout.LayoutParams row_lp=new LinearLayout.LayoutParams(-1,-2);
            row_lp.topMargin=Math.round(4*d);
            body.addView(line,row_lp);
        }
        ScrollView scroll=new ScrollView(h);
        scroll.setBackgroundColor(Theme.BG);
        scroll.addView(body);
        AlertDialog dialog=Theme.dialog(h).setTitle("Bug Test · Self-Check").setView(scroll)
                .setPositiveButton("Close",null)
                .setNeutralButton("Copy bug report",null)
                .setNegativeButton("Run again",null).create();
        Theme.show(dialog);
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{
            ClipboardManager clip=h.getSystemService(ClipboardManager.class);
            if(clip==null){Toast.makeText(h,"Clipboard unavailable",Toast.LENGTH_SHORT).show();return;}
            clip.setPrimaryClip(ClipData.newPlainText("DreamOS bug report",r.text()));
            Toast.makeText(h,"Bug report copied. Paste it into chat.",Toast.LENGTH_LONG).show();
        });
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->{dialog.dismiss();show(h);});
    }
}
