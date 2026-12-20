package dev.victorious.tools;

import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.os.*;
import android.widget.*;
import java.util.Locale;

/** Local, foreground-only resource diagnostics. No package list or device ID. */
public final class ControlCenter {
    private ControlCenter() {}
    /** True when the hosting activity is DreamOS Home, which provides the guest Bug Test. */
    static boolean guestBugTest(Activity a){
        if(!"dev.victorious.dreamos.home.Home".equals(a.getClass().getName()))return false;
        try{a.getClass().getMethod("showBugTest");return true;}
        catch(NoSuchMethodException|RuntimeException e){return false;}
    }
    static String abi(){
        String[] abis=Build.SUPPORTED_ABIS;
        return abis==null||abis.length==0?"unknown ABI":abis[0];
    }
    public static void show(Activity a,String edition) {
        ActivityManager service=a.getSystemService(ActivityManager.class);
        LinearLayout body=new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(20*a.getResources().getDisplayMetrics().density);
        body.setPadding(pad,pad,pad,pad);
        TextView report=new TextView(a);
        report.setTypeface(Typeface.MONOSPACE);
        report.setTextSize(14);report.setTextColor(Theme.TEXT);
        report.setLineSpacing(2,1.07f);
        body.addView(report);
        ScrollView scroll=new ScrollView(a);
        scroll.addView(body);scroll.setBackgroundColor(Theme.BG);body.setBackgroundColor(Theme.BG);
        AlertDialog dialog=Theme.dialog(a).setTitle("Control Center")
            .setView(scroll).setPositiveButton("Close",null)
            .setNeutralButton("Copy report",null)
            .setNegativeButton(guestBugTest(a) && !"Host".equals(edition)?"Bug Test":null,null).create();
        Runnable update=new Runnable(){
            long time=SystemClock.elapsedRealtime(),cpu=android.os.Process.getElapsedCpuTime();
            public void run(){
                if(!dialog.isShowing()||a.isDestroyed()||a.isFinishing())return;
                if(!report.isShown() && report.isAttachedToWindow()){report.postDelayed(this,2000);return;}
                long now=SystemClock.elapsedRealtime(),used=android.os.Process.getElapsedCpuTime();
                String load=now-time<300?"Sampling…":String.format(Locale.US,"%.1f%% of one core",
                    100.0*(used-cpu)/(now-time));
                cpu=used;time=now;
                ActivityManager.MemoryInfo ram=new ActivityManager.MemoryInfo();
                if(service!=null)service.getMemoryInfo(ram);
                StatFs disk=null;
                try{disk=new StatFs(a.getFilesDir().getPath());}catch(RuntimeException ignored){}
                report.setText(String.format(Locale.US,
                    "DreamOS 0.5.0 · %s\nAndroid %s · API %d\n%s\n\nAPP PROCESS\nCPU  %s\nPSS  %.1f MiB\n\nSYSTEM MEMORY\n%.2f / %.2f GiB available\n%s\n\nDATA STORAGE\n%.2f / %.2f GiB free\n\nUpdated every 2 seconds. CPU excludes other processes. RAM and storage are reported by Android.",
                    edition,Build.VERSION.RELEASE,Build.VERSION.SDK_INT,abi(),
                    load,Debug.getPss()/1024.0,ram.availMem/1073741824.0,ram.totalMem/1073741824.0,
                    ram.lowMemory?"Low memory · close unused apps":"No low-memory warning",
                    disk==null?0:disk.getAvailableBytes()/1073741824.0,disk==null?0:disk.getTotalBytes()/1073741824.0));
                report.postDelayed(this,2000);
            }
        };
        dialog.setOnDismissListener(d->report.removeCallbacks(update));
        Theme.show(dialog);
        if(dialog.getButton(AlertDialog.BUTTON_NEGATIVE)!=null && guestBugTest(a) && !"Host".equals(edition)){
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->{
                dialog.dismiss();
                try{a.getClass().getMethod("showBugTest").invoke(a);}
                catch(ReflectiveOperationException|RuntimeException e){Toast.makeText(a,"Bug Test unavailable",Toast.LENGTH_SHORT).show();}
            });
        }
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{
            ClipboardManager clipboard=a.getSystemService(ClipboardManager.class);
            if(clipboard==null){Toast.makeText(a,"Clipboard unavailable",Toast.LENGTH_SHORT).show();return;}
            clipboard.setPrimaryClip(ClipData.newPlainText("DreamOS",report.getText()));
            Toast.makeText(a,"Report copied",Toast.LENGTH_SHORT).show();
        });
        update.run();
    }
}
