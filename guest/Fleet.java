package dev.victorious.dreamos.home;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.*;
import android.net.Uri;
import android.widget.*;
import java.io.IOException;
import java.util.Arrays;
import dev.victorious.tools.Export;

final class Fleet {
    private static final String[][] APPS={
        {"ShizukuV","com.victorious.shizukuv","ShizukuV","Start manually with guest ADB or Magisk. Only compatible clients can connect. Approve each app separately."},
        {"VictorFiles","ai.victorious.filemanager.debug","VictorFiles","Files, archives and APK tools. Grant access only to the folders you need."},
        {"VictorGPS","com.victorious.gps","victorgps","Mock location for app testing. After installing, choose it in Developer options → Select mock location app. Every app in this guest sees the mock location while it runs, and apps can detect it."},
        {"VictorSuite","com.termux","VictorSuite","Terminal and Linux tools. Shares its package ID with Termux. Keep an existing Termux installation if you need its data."},
        {"DroidCommand AI","ai.droidcommand.app","droidcommand-AI","Optional device assistant. Set up permissions inside this guest."},
        {"Victorious Mesh","com.victorious.mesh","victorious-mesh","Optional guest network client."}
    };
    private final Home h;
    private final Export exporter;
    Fleet(Home h,Export exporter){this.h=h;this.exporter=exporter;}
    private String installed(String id){
        try{
            PackageInfo info=h.getPackageManager().getPackageInfo(id,PackageManager.MATCH_DISABLED_COMPONENTS);
            return (info.applicationInfo.enabled?"Installed · ":"Disabled · ")+info.versionName;
        }catch(PackageManager.NameNotFoundException e){return null;}
    }
    private boolean packed(String name){
        try{return Arrays.asList(h.getAssets().list("dreamos")).contains(name+".apk");}
        catch(IOException e){return false;}
    }
    void show(){
        String[] labels=new String[APPS.length];
        for(int i=0;i<labels.length;i++){
            String[] app=APPS[i];String state=installed(app[1]);
            labels[i]=app[0]+"\n"+(state!=null?state:packed(app[0])?"Included · tap to save":"Optional · GitHub releases");
        }
        new AlertDialog.Builder(h).setTitle("Victorious fleet").setItems(labels,(d,i)->select(APPS[i]))
            .setNegativeButton("Close",null).show();
    }
    private void select(String[] app){
        String id=app[1];
        AlertDialog.Builder dialog=new AlertDialog.Builder(h).setTitle(app[0]).setNegativeButton("Cancel",null);
        String msg=app[3]+"\n\n"+id;
        if(installed(id)!=null){
            Intent launch=h.getPackageManager().getLaunchIntentForPackage(id);
            if(launch!=null)dialog.setPositiveButton("Open", (d,w)->h.open(launch));
            dialog.setNeutralButton("App info",(d,w)->h.details(id));
        }else if(packed(app[0])){
            msg+="\n\n"+(id.equals("com.termux")?"ARM64 release":"Debug build for testing")+". Save to Downloads, then open the APK inside this VM to install.";
            dialog.setPositiveButton("Save APK",(d,w)->exporter.save(app[0]+".apk"));
        }else dialog.setPositiveButton("Releases",(d,w)->h.open(new Intent(Intent.ACTION_VIEW,
            Uri.parse("https://github.com/Victorious93/"+app[2]+"/releases"))));
        dialog.setMessage(msg).show();
    }
}
