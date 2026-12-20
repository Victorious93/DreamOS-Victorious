package dev.victorious.dreamos.host;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;

import java.util.Locale;
import dev.victorious.tools.Export;

public final class Dashboard extends Activity {
    static final int BG=dev.victorious.tools.Theme.BG, CARD=dev.victorious.tools.Theme.CARD, INK=dev.victorious.tools.Theme.TEXT,
        SUB=dev.victorious.tools.Theme.DIM, MINT=dev.victorious.tools.Theme.CYAN, LILAC=dev.victorious.tools.Theme.MAGENTA;
    static final String ROM="https://github.com/vmos-dev/vmos-plus-roms/releases/download/vmos-vmos-plus-file-47-1707e3e9bcf9/vmos-api35-arm64-user-20030.7z";
    final Export exporter=new Export(this);
    TextView info,check;
    Button choose,saveRom;
    File recovered;
    volatile boolean cancelling;
    boolean running;
    volatile boolean closed;
    int d(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable shape(int start,int end){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{start,end});
        g.setCornerRadius(d(19));return g;
    }
    <T extends View>T put(LinearLayout p,T v,int gap){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=d(gap);p.addView(v,lp);return v;
    }
    LinearLayout group(LinearLayout p,boolean vertical,int gap){
        LinearLayout l=put(p,new LinearLayout(this),gap);
        l.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);return l;
    }
    TextView line(LinearLayout p,String s,int size,int color,int gap){
        TextView t=put(p,new TextView(this),gap);t.setText(s);t.setTextColor(color);t.setTextSize(size);
        t.setIncludeFontPadding(false);t.setLineSpacing(d(3),1);return t;
    }
    TextView title(LinearLayout p,String s,int size,int color,int gap){
        TextView t=line(p,s,size,color,gap);t.setTypeface(Typeface.create("sans-serif-medium",0));return t;
    }
    Button button(LinearLayout p,String s,int bg,View.OnClickListener action){
        Button b=new Button(this);
        boolean horizontal=p.getOrientation()==LinearLayout.HORIZONTAL;
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(horizontal?0:-1,-2,horizontal?1:0);
        if(p.getChildCount()>0 && horizontal)lp.setMarginStart(d(9));
        if(!horizontal)lp.topMargin=d(16);
        p.addView(b,lp);
        b.setMinHeight(d(51));b.setAllCaps(false);b.setText(s);b.setTextSize(15);
        b.setTextColor(bg==MINT?BG:INK);b.setPadding(d(9),d(12),d(9),d(12));
        b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x35ffffff),shape(bg,bg),null));
        b.setOnClickListener(action);return b;
    }
    void go(Intent i){
        try{startActivity(i);}catch(RuntimeException e){Toast.makeText(this,"Could not open this action",Toast.LENGTH_LONG).show();}
    }
    void manager(){
        go(new Intent(Intent.ACTION_MAIN).setClassName("com.vmos.plus","com.vmos.plus.MainActivity")
                .addCategory(Intent.CATEGORY_LAUNCHER));
    }
    LinearLayout card(LinearLayout p){
        LinearLayout l=group(p,true,13);l.setBackground(shape(CARD,0xff101f2c));l.setPadding(d(17),d(17),d(17),d(17));return l;
    }
    void edition(LinearLayout p,boolean root){
        String name=root?"Rooted":"Standard";
        LinearLayout l=card(p);
        title(l,root?"02    /    MAGISK":"01    /    NO ROOT",11,root?LILAC:MINT,0).setLetterSpacing(.13f);
        title(l,"DreamOS "+name,23,INK,8);
        line(l,root?"Google Play, Superuser controls and VictorSuite.":"Google Play, VictorFiles, VictorGPS and ShizukuV with optional ADB access.",15,SUB,7);
        LinearLayout actions=group(l,false,15);
        button(actions,"Setup",0xff253b50,v->dev.victorious.tools.Theme.show(dev.victorious.tools.Theme.dialog(this).setTitle("Set up "+name)
            .setMessage("1. Open VMOS+ → New VM → Local. Pick the original Android 15 .7z. Create a separate VM for each edition.\n\n2. Boot once, shut down and open VM settings → Plugins. Enable Google Services. "+
                (root?"Enable Magisk, save and restart.":"Leave Magisk off, save and restart.")+
                "\n\n3. Return here and save the "+(root?"ZIP":"APK")+". Transfer it to this guest using VMOS+ file transfer. "+
                (root?"In the guest open Magisk → Modules → Install from storage. Choose the ZIP and restart.":"Open the APK in the guest and install it.")+
                "\n\n4. Open DreamOS → Fleet Manager. Save and install only the tools you want. ShizukuV, VictorFiles, VictorGPS and VictorRoot (Rooted only) are test builds.")
            .setPositiveButton("Open VMOS+",(dialog,w)->manager()).setNegativeButton("Close",null)));
        button(actions,root?"Save ZIP":"Save APK",0xff253b50,v->exporter.save(root?"DreamOS-Rooted-0.5.0-Magisk.zip":"DreamOS-Standard-0.5.0.apk"));
    }
    @Override public void onCreate(Bundle saved){
        setTheme(android.R.style.Theme_Material_NoActionBar);
        super.onCreate(saved);
        if(saved!=null)exporter.restore(saved.getString("export"));
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(BG);getWindow().setBackgroundDrawable(new ColorDrawable(BG));
        scroll.setOnApplyWindowInsetsListener((v,in)->{
            if(Build.VERSION.SDK_INT>=30){
                Insets b=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(b.left,b.top,b.right,b.bottom);
            }else{
                // Android 8-10 hosts: keep content clear of the status and navigation bars.
                v.setPadding(in.getSystemWindowInsetLeft(),in.getSystemWindowInsetTop(),
                        in.getSystemWindowInsetRight(),in.getSystemWindowInsetBottom());
            }
            return in;
        });
        LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);scroll.addView(p);
        p.setPadding(d(18),d(22),d(18),d(32));
        title(p,"VICTORIOUS    /    VMOS+",12,MINT,0).setLetterSpacing(.16f);
        title(p,"DreamOS",38,INK,7);
        info=line(p,"",14,SUB,6);
        LinearLayout hero=card(p);hero.setBackground(shape(0xff143e47,0xff142038));
        FrameLayout band=put(hero,new FrameLayout(this),0);
        LinearLayout words=new LinearLayout(this);words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(0,d(9),d(106),d(9));
        band.addView(words,new FrameLayout.LayoutParams(-1,-2));
        title(words,"Virtual machines",23,INK,0);
        line(words,"Create, start and back up your guests.",14,0xffc1dce1,7);
        band.addView(new Layers(this),new FrameLayout.LayoutParams(d(100),d(88),Gravity.END|Gravity.CENTER_VERTICAL));
        button(hero,"Open VMOS+    →",MINT,v->manager());
        button(hero,"Control Center",0xff253b50,v->dev.victorious.tools.ControlCenter.show(this,"Host"));
        LinearLayout rom=card(p);
        title(rom,"Android 15   /   ARM64",19,INK,0);
        check=line(rom,"Build 20030  ·  818 MiB  ·  Keep the .7z intact",14,SUB,6);
        LinearLayout actions=group(rom,false,14);
        button(actions,"Get ROM",0xff253b50,v->go(new Intent(Intent.ACTION_VIEW,Uri.parse(ROM))));
        choose=button(actions,"Check file",0xff253b50,v->{
            if(running){cancelling=true;choose.setEnabled(false);return;}
            try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),812);}
            catch(RuntimeException e){check.setText("No Android document picker found.");}
        });
        saveRom=button(rom,"Save recovered .7z",MINT,v->{
            try{
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .setType("application/x-7z-compressed").addCategory(Intent.CATEGORY_OPENABLE)
                    .putExtra(Intent.EXTRA_TITLE,"vmos-api35-arm64-user-20030.7z"),813);
            }catch(RuntimeException e){check.setText("No document picker available.");}
        });
        saveRom.setVisibility(View.GONE);
        File[] old=getCacheDir().listFiles((dir,name)->name.startsWith("dream-recover-"));
        if(old!=null)for(File f:old)if(System.currentTimeMillis()-f.lastModified()>86400000L)f.delete();
        title(p,"Guest setup",21,INK,23);
        line(p,"Use one fresh virtual machine per edition.",14,SUB,5);
        edition(p,false);edition(p,true);
        line(p,"Local test build  ·  DreamOS 0.5.0  /  VMOS+ 1.2.3.3",12,SUB,19);
        setContentView(scroll);
    }
    @Override protected void onResume(){
        super.onResume();
        info.setText(String.format(Locale.getDefault(),"Host Android %s    •    %.1f GiB available",Build.VERSION.RELEASE,new StatFs(getFilesDir().getPath()).getAvailableBytes()/1073741824.0));
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("export",exporter.pending());}
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        Uri uri=result==RESULT_OK&&data!=null?data.getData():null;
        if(code==Export.REQUEST){exporter.finish(uri);return;}
        if(uri==null || !"content".equals(uri.getScheme()) || running)return;
        if(code==813){
            if(recovered==null){check.setText("Check the ZIP again to prepare a verified copy.");return;}
            File file=recovered;
            recovered=null;
            setBusy(true,"Saving the verified ROM…");
            choose.setEnabled(false);
            new Thread(()->{
                String msg;
                try{
                    try(InputStream in=new FileInputStream(file);
                        OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                        if(out==null || file.length()!=RomCheck.SIZE)throw new IOException();
                        byte[] buffer=new byte[262144];
                        for(int n;(n=in.read(buffer))!=-1;)out.write(buffer,0,n);
                    }
                    msg="Saved. Choose New VM → Local in VMOS+ and select the new .7z.";
                }catch(Exception e){msg="Save failed. Remove the incomplete copy and check the source ZIP again.";}
                finally{file.delete();}
                final String resultText=msg;
                runOnUiThread(()->{if(!closed)setBusy(false,resultText);});
            },"SaveROM").start();
            return;
        }
        if(code!=812)return;
        discard();
        cancelling=false;
        setBusy(true,"Reading the selected file…");
        new Thread(()->inspect(uri),"DreamROM").start();
    }
    void setBusy(boolean busy,String message){
        running=busy;
        choose.setText(busy?"Cancel":"Check file");
        choose.setEnabled(true);
        check.setText(message);
        saveRom.setVisibility(recovered!=null && !busy?View.VISIBLE:View.GONE);
    }
    void inspect(Uri uri){
        File temp=null;
        RomCheck.State state=null;
        try(InputStream in=getContentResolver().openInputStream(uri)){
            if(in==null)throw new IOException();
            temp=File.createTempFile("dream-recover-",".tmp",getCacheDir());
            state=RomCheck.inspect(in,temp,p->{
                if(closed || cancelling)throw new InterruptedIOException();
                runOnUiThread(()->{if(!closed)check.setText("Checking build 20030  ·  "+p+"%");});
            });
        }catch(Exception e){state=null;}
        final File file=temp;
        final RomCheck.State result=state;
        runOnUiThread(()->{
            if(file!=null && (closed || cancelling || result!=RomCheck.State.WRAPPED))file.delete();
            if(closed)return;
            if(cancelling){setBusy(false,"Cancelled. The source is unchanged.");return;}
            if(result==null){setBusy(false,"Read failed. Check local storage, download completion and file access.");return;}
            String msg;
            switch(result){
                case VERIFIED: msg="Verified · Build 20030. Choose New VM → Local in VMOS+."; break;
                case WRAPPED: recovered=file;msg="Verified ROM inside a ZIP. Save the .7z below and import that copy.";break;
                case SHORT: msg="Too short for build 20030. Check whether the download finished.";break;
                case LARGE: msg="Larger than build 20030. Check the selected version.";break;
                case ZIP: msg="ZIP does not contain a single supported .7z. Use the ROM file, not a module or backup.";break;
                case OTHER: msg="Expected a 7z archive. Check for a download page or another file type.";break;
                case SPACE: msg="Free at least 882 MiB for a temporary ROM copy, plus space to save it.";break;
                default: msg="Size matches but SHA-256 differs. Download build 20030 again.";
            }
            setBusy(false,msg);
        });
    }
    void discard(){if(recovered!=null){recovered.delete();recovered=null;}}
    @Override protected void onDestroy(){closed=true;discard();super.onDestroy();}
    static final class Layers extends View {
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        Layers(Context c){super(c);}
        @Override protected void onDraw(Canvas c){
            c.scale(getWidth()/100f,getHeight()/88f);
            for(int i=2;i>=0;i--){
                float y=6+i*16;
                Path p=new Path();p.moveTo(50,y);p.lineTo(94,y+21);p.lineTo(50,y+42);p.lineTo(6,y+21);p.close();
                pen.setStyle(Paint.Style.FILL);pen.setColor(i==0?MINT:0xff1d3851);c.drawPath(p,pen);
                pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(2);pen.setColor(i==2?LILAC:MINT);c.drawPath(p,pen);
            }
            pen.setColor(BG);pen.setStrokeWidth(4);c.drawLine(36,21,50,33,pen);c.drawLine(50,33,64,21,pen);
        }
    }
}
