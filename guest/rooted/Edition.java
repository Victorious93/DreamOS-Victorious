package dev.victorious.dreamos.home;

import android.app.AlertDialog;
import android.content.Intent;
import android.widget.*;
import java.io.*;
import java.util.concurrent.TimeUnit;

final class Edition {
    static final String NAME="ROOTED";
    private TextView status;
    private Button check,setDefaults;
    private volatile java.lang.Process defaultsRun;
    private volatile java.lang.Process probe;
    private volatile boolean closed;
    private void superuser(Home h){
        Intent i=h.getPackageManager().getLaunchIntentForPackage("com.topjohnwu.magisk");
        if(i==null){
            dev.victorious.tools.Theme.show(dev.victorious.tools.Theme.dialog(h).setTitle("Magisk unavailable")
                .setMessage("In VMOS+ shut down this guest, open VM settings → Plugins and install Magisk. Save and restart.")
                .setPositiveButton("OK",null));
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
        setDefaults=h.button(h.row(panel),"Set my default apps with root",v->chooseDefaults(h));
        h.label(panel,"Hold an app below to manage its access.",13,Home.DIM);
    }
    void appMenu(Home h,String title,String id){
        dev.victorious.tools.Theme.show(dev.victorious.tools.Theme.dialog(h).setTitle(title)
            .setMessage(id+"\n\nIn Magisk → Superuser, turn off this app’s switch. If it is absent, deny its next request. Restart the app to close existing sessions. This does not hide root.")
            .setPositiveButton("Open Magisk",(d,w)->superuser(h))
            .setNeutralButton("App info",(d,w)->h.details(id))
            .setNegativeButton("Cancel",null));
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
    /** Lists the defaults your installed Victorious apps can take, then applies the ticked ones in one su call. */
    private void chooseDefaults(Home h){
        Defaults d=h.defaults;
        int user=android.os.Process.myUid()/100000;
        java.util.List<Integer> slots=new java.util.ArrayList<>();
        java.util.List<String> names=new java.util.ArrayList<>();
        for(int i=0;i<Defaults.SLOTS;i++){
            if(d.isSet(i)||d.rootCommand(i,user)==null)continue;
            slots.add(i);names.add(Defaults.LABELS[i]);
        }
        if(slots.isEmpty()){
            dev.victorious.tools.Theme.show(dev.victorious.tools.Theme.dialog(h).setTitle("Default apps")
                .setMessage("Every default that an installed Victorious app can take is already set. Install more from Fleet Manager, or check Default apps.")
                .setPositiveButton("Default apps",(x,w)->d.show()).setNegativeButton("Close",null));
            return;
        }
        boolean[] ticked=new boolean[slots.size()];
        for(int i=0;i<ticked.length;i++)ticked[i]=slots.get(i)!=Defaults.MOCK;
        dev.victorious.tools.Theme.show(dev.victorious.tools.Theme.dialog(h).setTitle("Set with root")
            .setMultiChoiceItems(names.toArray(new String[0]),ticked,(x,i,on)->ticked[i]=on)
            .setPositiveButton("Set",(x,w)->{
                StringBuilder script=new StringBuilder();
                for(int i=0;i<ticked.length;i++){
                    if(!ticked[i])continue;
                    String command=d.rootCommand(slots.get(i),user);
                    if(command!=null)script.append(script.length()==0?"":"; ").append(command);
                }
                if(script.length()>0)applyDefaults(h,script.toString());
            })
            .setNegativeButton("Cancel",null));
    }
    private void applyDefaults(Home h,String script){
        setDefaults.setEnabled(false);status.setText("Waiting for Magisk approval to set default apps…");
        new Thread(()->{
            boolean ran=false;
            try{
                defaultsRun=new ProcessBuilder("su","-c",script).redirectErrorStream(true).start();
                defaultsRun.getOutputStream().close();
                ran=!closed && defaultsRun.waitFor(60,TimeUnit.SECONDS);
            }catch(InterruptedException e){Thread.currentThread().interrupt();}
            catch(IOException|SecurityException ignored){}
            finally{java.lang.Process p=defaultsRun;if(p!=null && p.isAlive())p.destroyForcibly();}
            boolean finished=ran;
            if(!closed)h.runOnUiThread(()->{
                setDefaults.setEnabled(true);
                status.setText(finished?"Default apps updated where Android accepted the change. The list shows what is set now.":"Root unavailable, denied or timed out. No defaults were confirmed.");
                h.defaults.show();
            });
        },"GuestDefaults").start();
    }
    private void stopProbe(){java.lang.Process p=probe;if(p!=null && p.isAlive())p.destroyForcibly();}
    void stop(){closed=true;stopProbe();java.lang.Process p=defaultsRun;if(p!=null && p.isAlive())p.destroyForcibly();}
}
