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
    public static void show(Activity a,String edition) {
        ActivityManager service=a.getSystemService(ActivityManager.class);
        LinearLayout body=new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(20*a.getResources().getDisplayMetrics().density);
        body.setPadding(pad,pad,pad,pad);
        TextView report=new TextView(a);
        report.setTypeface(Typeface.MONOSPACE);
        report.setTextSize(14);
        report.setLineSpacing(2,1.07f);
        body.addView(report);
        ScrollView scroll=new ScrollView(a);
        scroll.addView(body);
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle("Control Center")
            .setView(scroll).setPositiveButton("Close",null)
            .setNeutralButton("Copy report",null).create();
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
                service.getMemoryInfo(ram);
                StatFs disk=new StatFs(a.getFilesDir().getPath());
                report.setText(String.format(Locale.US,
                    "DreamOS 0.5.0 · %s\nAndroid %s · API %d\n%s\n\nAPP PROCESS\nCPU  %s\nPSS  %.1f MiB\n\nSYSTEM MEMORY\n%.2f / %.2f GiB available\n%s\n\nDATA STORAGE\n%.2f / %.2f GiB free\n\nUpdated every 2 seconds. CPU excludes other processes. RAM and storage are reported by Android.",
                    edition,Build.VERSION.RELEASE,Build.VERSION.SDK_INT,Build.SUPPORTED_ABIS[0],
                    load,Debug.getPss()/1024.0,ram.availMem/1073741824.0,ram.totalMem/1073741824.0,
                    ram.lowMemory?"Low memory · close unused apps":"No low-memory warning",
                    disk.getAvailableBytes()/1073741824.0,disk.getTotalBytes()/1073741824.0));
                report.postDelayed(this,2000);
            }
        };
        dialog.setOnDismissListener(d->report.removeCallbacks(update));
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{
            ClipboardManager clipboard=a.getSystemService(ClipboardManager.class);
            clipboard.setPrimaryClip(ClipData.newPlainText("DreamOS",report.getText()));
            Toast.makeText(a,"Report copied",Toast.LENGTH_SHORT).show();
        });
        update.run();
    }
}
