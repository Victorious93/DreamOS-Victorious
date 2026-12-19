package dev.victorious.tools;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;
import java.io.*;

public final class Export {
    public static final int REQUEST=811;
    private final Activity owner;
    private String pending;
    private boolean busy;
    public Export(Activity activity){owner=activity;}
    public String pending(){return pending;}
    public void restore(String name){pending=name;}
    public void save(String name){
        if(busy||pending!=null){message("Finish the current export first.");return;}
        pending=name;
        try{
            owner.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType(name.endsWith(".apk")?"application/vnd.android.package-archive":"application/zip")
                .putExtra(Intent.EXTRA_TITLE,name),REQUEST);
        }catch(RuntimeException e){pending=null;message("No document picker available.");}
    }
    private void message(String msg){Toast.makeText(owner,msg,Toast.LENGTH_LONG).show();}
    public void finish(Uri uri){
        final String file=pending;
        pending=null;
        if(file==null||uri==null||!"content".equals(uri.getScheme()))return;
        busy=true;
        message("Saving "+file);
        new Thread(()->{
            boolean success=false;
            try(InputStream in=owner.getAssets().open("dreamos/"+file);
                OutputStream out=owner.getContentResolver().openOutputStream(uri,"wt")){
                if(out==null)throw new IOException();
                byte[] buf=new byte[65536];
                for(int n;(n=in.read(buf))!=-1;)out.write(buf,0,n);
                out.flush();
                success=true;
            }catch(Exception e){success=false;}
            final boolean ok=success;
            owner.runOnUiThread(()->{
                busy=false;
                if(!owner.isFinishing()&&!owner.isDestroyed())message(ok?"Saved "+file:"Export failed. Delete any incomplete copy and retry.");
            });
        },"DreamExport").start();
    }
}
