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
import java.security.MessageDigest;
import java.util.Locale;
import dev.victorious.tools.Export;

public final class Dashboard extends Activity {
    static final int BG=0xff08131d, CARD=0xff122230, INK=0xffeff7ff, SUB=0xffb1c6d7,
        MINT=0xff65edc9, LILAC=0xffc6b2ff;
    static final String ROM="https://github.com/vmos-dev/vmos-plus-roms/releases/download/vmos-vmos-plus-file-47-1707e3e9bcf9/vmos-api35-arm64-user-20030.7z";
    static final String DIGEST="1707e3e9bcf9a2441405ec66890f8aa8608b7e83bb4233cd6823a04ad070e4dc";
    final Export exporter=new Export(this);
    TextView info,check;
    Button choose;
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
        button(actions,"Setup",0xff253b50,v->new AlertDialog.Builder(this).setTitle("Set up "+name)
            .setMessage("1. Open VMOS+ → New VM → Local. Pick the original Android 15 .7z. Create a separate VM for each edition.\n\n2. Boot once, shut down and open VM settings → Plugins. Enable Google Services. "+
                (root?"Enable Magisk, save and restart.":"Leave Magisk off, save and restart.")+
                "\n\n3. Return here and save the "+(root?"ZIP":"APK")+". Transfer it to this guest using VMOS+ file transfer. "+
                (root?"In the guest open Magisk → Modules → Install from storage. Choose the ZIP and restart.":"Open the APK in the guest and install it.")+
                "\n\n4. Open DreamOS → Victorious fleet. Save and install only the tools you want. ShizukuV, VictorFiles and VictorGPS are test builds.")
            .setPositiveButton("Open VMOS+",(dialog,w)->manager()).setNegativeButton("Close",null).show());
        button(actions,root?"Save ZIP":"Save APK",0xff253b50,v->exporter.save(root?"DreamOS-Rooted-0.3.0-Magisk.zip":"DreamOS-Standard-0.3.0.apk"));
    }
    @Override public void onCreate(Bundle saved){
        setTheme(android.R.style.Theme_Material_NoActionBar);
        super.onCreate(saved);
        if(saved!=null)exporter.restore(saved.getString("export"));
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(BG);
        scroll.setOnApplyWindowInsetsListener((v,in)->{
            if(Build.VERSION.SDK_INT>=30){
                Insets b=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(b.left,b.top,b.right,b.bottom);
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
        LinearLayout rom=card(p);
        title(rom,"Android 15   /   ARM64",19,INK,0);
        check=line(rom,"Build 20030  ·  818 MiB  ·  Keep the .7z intact",14,SUB,6);
        LinearLayout actions=group(rom,false,14);
        button(actions,"Get ROM",0xff253b50,v->go(new Intent(Intent.ACTION_VIEW,Uri.parse(ROM))));
        choose=button(actions,"Check file",0xff253b50,v->{
            try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),812);}
            catch(ActivityNotFoundException e){check.setText("No Android document picker found.");}
        });
        title(p,"Guest setup",21,INK,23);
        line(p,"Use one fresh virtual machine per edition.",14,SUB,5);
        edition(p,false);edition(p,true);
        line(p,"Local test build  ·  DreamOS 0.3.0  /  VMOS+ 1.2.3.3",12,SUB,19);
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
        if(code!=812||uri==null||!"content".equals(uri.getScheme()))return;
        choose.setEnabled(false);check.setText("Checking the selected ROM…");
        new Thread(()->{
            String msg;
            try(InputStream in=getContentResolver().openInputStream(uri)){
                if(in==null)throw new IOException();
                byte[] buf=new byte[262144];long total=0;
                MessageDigest hash=MessageDigest.getInstance("SHA-256");
                for(int n;(n=in.read(buf))!=-1;){
                    if(closed)return;
                    total+=n;if(total>857353983L)break;hash.update(buf,0,n);
                }
                StringBuilder hex=new StringBuilder();
                for(byte b:hash.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));
                msg=total==857353983L&&DIGEST.contentEquals(hex)?"Verified · Android 15 build 20030. Choose New VM → Local in VMOS+.":"Different or incomplete file. Expected Android 15 build 20030.";
            }catch(Exception e){msg="Unable to read this file. Choose a local copy.";}
            String resultText=msg;
            if(!closed)runOnUiThread(()->{check.setText(resultText);choose.setEnabled(true);});
        },"DreamROM").start();
    }
    @Override protected void onDestroy(){closed=true;super.onDestroy();}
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
