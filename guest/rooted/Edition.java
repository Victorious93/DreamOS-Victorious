package dev.victorious.dreamos.home;

import android.app.AlertDialog;
import android.content.Intent;
import android.widget.*;
import java.io.*;
import java.util.concurrent.TimeUnit;

final class Edition {
    static final String NAME="ROOTED";
    private TextView status;
    private Button check;
    private volatile java.lang.Process probe;
    private volatile boolean closed;
    private void superuser(Home h){
        Intent i=h.getPackageManager().getLaunchIntentForPackage("com.topjohnwu.magisk");
        if(i==null){
            new AlertDialog.Builder(h).setTitle("Magisk unavailable")
                .setMessage("In VMOS+ shut down this guest, open VM settings → Plugins and install Magisk. Save and restart.")
                .setPositiveButton("OK",null).show();
            return;
        }
        h.open(i.putExtra("section","superuser"));
    }
    void panel(Home h,LinearLayout body){
        LinearLayout panel=h.panel(body);
        h.label(panel,"Guest root",17,Home.MINT);
        status=h.label(panel,"Unchecked. Check root requests access to run id -u once.",14,Home.WHITE);
        LinearLayout controls=h.row(panel);
        h.button(controls,"Superuser",v->superuser(h));
        check=h.button(controls,"Check root",v->verifyRoot(h));
        h.label(panel,"Hold an app below to manage its access.",13,Home.DIM);
    }
    void appMenu(Home h,String title,String id){
        new AlertDialog.Builder(h).setTitle(title)
            .setMessage(id+"\n\nIn Magisk → Superuser, turn off this app’s switch. If it is absent, deny its next request. Restart the app to close existing sessions. This does not hide root.")
            .setPositiveButton("Open Magisk",(d,w)->superuser(h))
            .setNeutralButton("App info",(d,w)->h.details(id))
            .setNegativeButton("Cancel",null).show();
    }
    private void verifyRoot(Home h){
        check.setEnabled(false);status.setText("Waiting for Magisk approval…");
        new Thread(()->{
            String message="Root unavailable or denied.";
            try{
                probe=new ProcessBuilder("su","-c","/system/bin/id -u").start();
                probe.getOutputStream().close();
                if(!closed && probe.waitFor(30,TimeUnit.SECONDS)){
                    try(BufferedReader reader=new BufferedReader(new InputStreamReader(probe.getInputStream()))){
                        if(probe.exitValue()==0 && "0".equals(reader.readLine()))message="Verified UID 0 for this check. Revoke access in Magisk when finished.";
                    }
                }else message="Timed out. Check Magisk permissions.";
            }catch(InterruptedException e){Thread.currentThread().interrupt();}
            catch(IOException|SecurityException ignored){}
            finally{stopProbe();}
            String result=message;
            if(!closed)h.runOnUiThread(()->{status.setText(result);check.setEnabled(true);});
        },"GuestRootCheck").start();
    }
    private void stopProbe(){java.lang.Process p=probe;if(p!=null && p.isAlive())p.destroyForcibly();}
    void stop(){closed=true;stopProbe();}
}
