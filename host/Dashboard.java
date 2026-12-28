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
import dev.victorious.tools.BugReport;

public final class Dashboard extends Activity {
    static final int BG=dev.victorious.tools.Theme.BG, CARD=dev.victorious.tools.Theme.CARD, INK=dev.victorious.tools.Theme.TEXT,
        SUB=dev.victorious.tools.Theme.DIM, MINT=dev.victorious.tools.Theme.CYAN, LILAC=dev.victorious.tools.Theme.MAGENTA;
    static final String ROM="https://github.com/vmos-dev/vmos-plus-roms/releases/download/vmos-vmos-plus-file-47-1707e3e9bcf9/vmos-api35-arm64-user-20030.7z";
    static final int REQ_CHECK_FILE=812, REQ_SAVE_RECOVERED=813, REQ_SAVE_BUILTIN=814, REQ_DOWNLOAD=815;

    final Export exporter=new Export(this);
    BundleConfig bundle=BundleConfig.defaults();
    TextView info,check,embeddedStatus,preflightStatus;
    Button preflight;
    boolean preflightRunning;
    Button choose,saveRom,saveBuiltIn,downloadButton;
    File recovered;
    volatile boolean cancelling;
    volatile boolean cancellingBuiltIn;
    boolean running;
    boolean exportingBuiltIn;
    volatile boolean closed;

    int d(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable shape(int start,int end){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{start,end});
        g.setCornerRadius(d(19));return g;
    }
    GradientDrawable outlinedCard(int start,int end,int stroke){
        GradientDrawable g=shape(start,end);
        g.setStroke(Math.max(1,d(1)),stroke);
        return g;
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
        if(!horizontal)lp.topMargin=d(14);
        p.addView(b,lp);
        b.setMinHeight(d(49));b.setAllCaps(false);b.setText(s);b.setTextSize(15);
        b.setTextColor(bg==MINT?BG:INK);b.setPadding(d(10),d(11),d(10),d(11));
        b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x35ffffff),shape(bg,bg),null));
        b.setOnClickListener(action);return b;
    }
    void go(Intent i){
        try{startActivity(i);}catch(RuntimeException e){Toast.makeText(this,"Could not open this action",Toast.LENGTH_LONG).show();}
    }
    void manager(){
        if(exportingBuiltIn || running){
            Toast.makeText(this,"Wait for the ROM operation to finish.",Toast.LENGTH_SHORT).show();
            return;
        }
        go(new Intent(Intent.ACTION_MAIN).setClassName("com.vmos.plus","com.vmos.plus.MainActivity")
                .addCategory(Intent.CATEGORY_LAUNCHER));
    }
    LinearLayout card(LinearLayout p){
        LinearLayout l=group(p,true,13);l.setBackground(outlinedCard(CARD,0xff101f2c,0x4400e5ff));l.setPadding(d(17),d(17),d(17),d(17));return l;
    }
    BundleConfig loadBundleConfig(){
        try(InputStream in=getAssets().open(BundleConfig.ASSET_PATH)){
            return BundleConfig.parse(in);
        }catch(IOException e){
            return BundleConfig.defaults();
        }
    }
    String bootGuideMessage(boolean root){
        String pkg=root?"ZIP":"APK";
        String romStep=bundle.romEmbedded
            ?"1. Tap Save Built-In ROM above once to save "+bundle.romFilename+" to your phone storage (no download needed).\n\n"
                +"2. Tap Launch Engine -> New VM -> Local and pick "+bundle.romFilename+". Create one VM for "+(root?"Rooted":"Non-Rooted")+"."
            :"1. Tap Launch Engine -> New VM -> Local and pick the verified Android 15 .7z (build 20030). Create one VM for "+(root?"Rooted":"Non-Rooted")+".";
        int stepOffset=bundle.romEmbedded?3:2;
        return romStep
            +"\n\n"+stepOffset+". Boot once, shut down and open VM settings -> Plugins. Enable Google Services. "
            +(root?"Enable Magisk, save and restart.":"Leave Magisk off, save and restart.")
            +"\n\n"+(stepOffset+1)+". Return here and tap Save "+pkg+". Transfer it into this guest using VMOS+ file transfer. "
            +(root?"In the guest open Magisk -> Modules -> Install from storage, choose the ZIP and restart."
                  :"Open the APK in the guest and install it.")
            +"\n\n"+(stepOffset+2)+". Open DreamOS -> Fleet Manager to install only the Victorious tools you want. "
            +(root?"Rooted includes VictorSuite and VictorRoot diagnostics.":"Non-Rooted includes VictorFiles, VictorGPS and ShizukuV.");
    }
    void edition(LinearLayout p,boolean root){
        String name=root?"Rooted":"Non-Rooted";
        LinearLayout l=card(p);
        l.setBackground(outlinedCard(CARD,root?0xff1d1228:0xff101f2c,root?0x55ff2bd6:0x5500e5ff));
        title(l,root?"02    /    ROOTED (MAGISK)":"01    /    NON-ROOTED (STANDARD)",11,root?LILAC:MINT,0).setLetterSpacing(.13f);
        title(l,"DreamOS "+name,23,INK,8);
        line(l,root
            ?"Android 15 guest with Magisk 30.7 superuser, Google Play, VictorSuite and VictorRoot."
            :"Android 15 guest with Google Play, VictorFiles, VictorGPS, ShizukuV and optional ADB.",15,SUB,7);
        LinearLayout primary=group(l,false,15);
        button(primary,"Launch Engine",root?0xff3a1d44:MINT,v->manager());
        button(primary,root?"Save ZIP":"Save APK",0xff253b50,v->exporter.save(root?"DreamOS-Rooted-0.5.0-Magisk.zip":"DreamOS-Standard-0.5.0.apk"));
        button(l,"Boot Guide",0xff1b2b3e,v->dev.victorious.tools.Theme.show(dev.victorious.tools.Theme.dialog(this)
            .setTitle("Boot DreamOS "+name)
            .setMessage(bootGuideMessage(root))
            .setPositiveButton("Launch Engine",(dialog,w)->manager())
            .setNegativeButton("Close",null)));
    }
    @Override public void onCreate(Bundle saved){
        setTheme(android.R.style.Theme_Material_NoActionBar);
        super.onCreate(saved);
        bundle=loadBundleConfig();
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
        title(p,"VICTORIOUS    /    DREAMOS ENGINE",12,MINT,0).setLetterSpacing(.16f);
        title(p,"DreamOS",38,INK,7);
        info=line(p,"",14,SUB,6);

        // Status Banner Card: Built-In ROM Ready vs External ROM Mode
        LinearLayout hero=card(p);
        hero.setBackground(outlinedCard(
            bundle.romEmbedded?0xff0f3542:0xff1a1530,
            0xff111b2e,
            bundle.romEmbedded?0x8800e5ff:0x88ff2bd6));
        FrameLayout band=put(hero,new FrameLayout(this),0);
        LinearLayout words=new LinearLayout(this);words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(0,d(4),d(106),d(4));
        band.addView(words,new FrameLayout.LayoutParams(-1,-2));
        title(words,bundle.romEmbedded?"BUILT-IN ROM READY":"EXTERNAL ROM MODE",11,bundle.romEmbedded?MINT:LILAC,0).setLetterSpacing(.14f);
        title(words,bundle.romEmbedded?"All-in-One Android 15 ROM":"DreamOS Boot Hub",22,INK,6);
        line(words,bundle.romEmbedded
            ?"Build 20030 (818 MiB) is packed inside this app. Save it once, then import into VMOS+ for your ROMs."
            :"Save and verify build 20030 below. Then choose New VM → Local in VMOS+ and select the verified .7z.",14,0xffc1dce1,6);
        band.addView(new Layers(this),new FrameLayout.LayoutParams(d(100),d(88),Gravity.END|Gravity.CENTER_VERTICAL));

        if(bundle.romEmbedded){
            embeddedStatus=line(hero,"Ready to extract "+bundle.romFilename+" (no download required).",13,MINT,10);
            saveBuiltIn=button(hero,"Save Built-In ROM",MINT,v->{
                if(exportingBuiltIn){cancellingBuiltIn=true;saveBuiltIn.setEnabled(false);return;}
                if(running){Toast.makeText(this,"Finish the current ROM check first.",Toast.LENGTH_SHORT).show();return;}
                try{
                    startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .setType("application/x-7z-compressed").addCategory(Intent.CATEGORY_OPENABLE)
                        .putExtra(Intent.EXTRA_TITLE,bundle.romFilename),REQ_SAVE_BUILTIN);
                }catch(RuntimeException e){embeddedStatus.setText("No Android document picker available.");}
            });
            button(hero,"Launch Engine    ->",0xff253b50,v->manager());
        }else{
            button(hero,"Launch Engine    ->",MINT,v->manager());
        }

        LinearLayout rom=card(p);
        title(rom,"Step 1   •   Android 15 ARM64",17,INK,0);
        check=line(rom,"Choose Downloads and keep this screen open. Already have the .7z? Tap Check file.",14,SUB,6);
        if(!bundle.romEmbedded)downloadButton=button(rom,"Download and verify  ·  818 MiB",MINT,v->requestDownload());
        LinearLayout actions=group(rom,false,14);
        button(actions,"Get ROM",0xff253b50,v->go(new Intent(Intent.ACTION_VIEW,Uri.parse(ROM))));
        choose=button(actions,"Check file",0xff253b50,v->{
            if(running){cancelling=true;choose.setEnabled(false);return;}
            if(exportingBuiltIn){Toast.makeText(this,"Finish saving the built-in ROM first.",Toast.LENGTH_SHORT).show();return;}
            try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),REQ_CHECK_FILE);}
            catch(RuntimeException e){check.setText("No Android document picker found.");}
        });
        saveRom=button(rom,"Save recovered .7z",MINT,v->{
            try{
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .setType("application/x-7z-compressed").addCategory(Intent.CATEGORY_OPENABLE)
                    .putExtra(Intent.EXTRA_TITLE,"vmos-api35-arm64-user-20030.7z"),REQ_SAVE_RECOVERED);
            }catch(RuntimeException e){check.setText("No document picker available.");}
        });
        saveRom.setVisibility(View.GONE);
        // Focused ROM Boot Hub section
        title(p,bundle.isDual()?"Step 2   •   Choose an edition":"Step 2   •   Set up your guest",21,INK,22);
        line(p,bundle.isDual()
            ?"Run Non-Rooted and Rooted side by side in separate VMs inside this app."
            :"Focused single-edition build ("+bundle.editionLabel()+").",14,SUB,5);
        if(bundle.hasStandard())edition(p,false);
        if(bundle.hasRooted())edition(p,true);

        // Tools & ROM Verifier tucked neatly below
        title(p,"Diagnostics & ROM Tools",18,INK,22);
        LinearLayout tools=card(p);
        title(tools,"Control Center",17,INK,0);
        line(tools,"Inspect host RAM, storage, process memory and copy a safe diagnostic report.",14,SUB,6);
        button(tools,"Open Control Center",0xff253b50,v->dev.victorious.tools.ControlCenter.show(this,"Host"));

        LinearLayout pre=card(p);
        title(pre,"Pre-Flight Check",17,INK,0);
        preflightStatus=line(pre,"Read-only check of this phone, storage, engine and "
            +(bundle.romEmbedded?"the built-in ROM":"the DreamOS bundle")+" before you save or import.",14,SUB,6);
        preflight=button(pre,bundle.romEmbedded?"Run Pre-Flight Check (verifies built-in ROM)":"Run Pre-Flight Check",0xff253b50,v->runPreFlight());

        File[] old=getCacheDir().listFiles((dir,name)->name.startsWith("dream-recover-"));
        if(old!=null)for(File f:old)if(System.currentTimeMillis()-f.lastModified()>86400000L)f.delete();

        line(p,"DreamOS "+bundle.version+"  ·  "+bundle.editionLabel()+"  ·  VMOS+ 1.2.3.3",12,SUB,19);
        setContentView(scroll);
    }
    @Override protected void onResume(){
        super.onResume();
        double availGb=0.0;
        try{availGb=new StatFs(getFilesDir().getPath()).getAvailableBytes()/1073741824.0;}
        catch(RuntimeException ignored){}
        info.setText(String.format(Locale.getDefault(),"Host Android %s  •  %.1f GiB free  •  %s",
            Build.VERSION.RELEASE,availGb,bundle.romEmbedded?"Built-In ROM":"External ROM"));
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("export",exporter.pending());}
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        Uri uri=result==RESULT_OK&&data!=null?data.getData():null;
        if(code==Export.REQUEST){exporter.finish(uri);return;}
        if(uri==null || !"content".equals(uri.getScheme()))return;
        if(code==REQ_SAVE_BUILTIN){
            if(exportingBuiltIn || running || !bundle.romEmbedded)return;
            exportBuiltInRom(uri);
            return;
        }
        if(running || exportingBuiltIn)return;
        if(code==REQ_DOWNLOAD){download(uri);return;}
        if(code==REQ_SAVE_RECOVERED){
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
                    msg=verifyDestination(uri,false);
                }catch(Exception e){msg="Save failed. Remove the incomplete copy and check the source ZIP again.";}
                finally{file.delete();}
                final String resultText=msg;
                runOnUiThread(()->{if(!closed)setBusy(false,resultText);});
            },"SaveROM").start();
            return;
        }
        if(code!=REQ_CHECK_FILE)return;
        discard();
        cancelling=false;
        setBusy(true,"Reading the selected file…");
        new Thread(()->inspect(uri),"DreamROM").start();
    }
    void requestDownload(){
        if(running||exportingBuiltIn)return;
        try{
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("application/x-7z-compressed")
                .putExtra(Intent.EXTRA_TITLE,"vmos-api35-arm64-user-20030.7z"),REQ_DOWNLOAD);
        }catch(RuntimeException e){check.setText("No document picker. Use Get ROM to download in your browser.");}
    }
    void download(Uri uri){
        discard();
        cancelling=false;
        setBusy(true,"Connecting to GitHub…");
        new Thread(()->{
            String msg;
            try{
                RomCheck.State state;
                try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                    if(out==null)throw new IOException();
                    state=RomDownload.fetch(out,()->closed||cancelling,pct->{
                        if(closed||cancelling)throw new InterruptedIOException();
                        runOnUiThread(()->{if(!closed)check.setText("Downloading Android 15  ·  "+pct+"%");});
                    });
                }
                if(closed||cancelling)throw new InterruptedIOException();
                msg=state==RomCheck.State.VERIFIED?verifyDestination(uri,false):
                    "Download failed verification ("+state+"). Delete the incomplete file and retry.";
            }catch(IOException|RuntimeException e){
                msg=cancelling?"Cancelled. Delete the partial download before retrying.":
                    "Download interrupted. Check your connection and free space. Delete any partial file, then retry or use Get ROM.";
            }
            final String result=msg;
            runOnUiThread(()->{if(!closed)setBusy(false,result);});
        },"DreamDownload").start();
    }
    void setBuiltInBusy(boolean busy,String message){
        exportingBuiltIn=busy;
        if(saveBuiltIn!=null){
            saveBuiltIn.setText(busy?"Cancel Extraction":"Save Built-In ROM");
            saveBuiltIn.setEnabled(true);
        }
        if(embeddedStatus!=null)embeddedStatus.setText(message);
    }
    String verifyDestination(Uri uri,boolean builtIn) throws InterruptedIOException {
        RomCheck.State state;
        try(InputStream saved=getContentResolver().openInputStream(uri)){
            state=RomCheck.verifySaved(saved,pct->{
                if(closed || (builtIn?cancellingBuiltIn:cancelling))throw new InterruptedIOException();
                runOnUiThread(()->{
                    if(!closed)(builtIn?embeddedStatus:check).setText("Verifying saved ROM  ·  "+pct+"%");
                });
            });
        }catch(InterruptedIOException e){
            throw e;
        }catch(IOException | RuntimeException e){
            return "Could not reopen the saved ROM. Use Check file before importing, or save to Downloads.";
        }
        if(state!=RomCheck.State.VERIFIED)
            return "Saved file failed verification ("+state+"). Do not import it. Save again to local storage.";
        return "Saved and verified Android 15. Tap Launch Engine → New VM → Local and select the saved .7z.";
    }
    void exportBuiltInRom(Uri uri){
        cancellingBuiltIn=false;
        setBuiltInBusy(true,"Extracting built-in ROM  ·  0%");
        new Thread(()->{
            String msg;
            try{
                try(InputStream in=getAssets().open(bundle.romAsset);
                    OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                    if(out==null)throw new IOException("No output stream");
                    long written=0;
                    int last=-1;
                    byte[] buf=new byte[262144];
                    for(int n;(n=in.read(buf))!=-1;){
                        if(closed || cancellingBuiltIn)throw new InterruptedIOException();
                        out.write(buf,0,n);
                        written+=n;
                        int pct=(int)(written*100/RomCheck.SIZE);
                        if(pct!=last){
                            last=pct;
                            runOnUiThread(()->{if(!closed)embeddedStatus.setText("Saving ROM  ·  "+pct+"%");});
                        }
                    }
                    out.flush();
                }
                msg=verifyDestination(uri,true);
            }catch(InterruptedIOException e){
                msg="Extraction cancelled. Delete any partial file before retrying.";
            }catch(Exception e){
                msg="Extraction failed. Check free storage (~900 MiB needed) and retry.";
            }
            final String resultText=msg;
            runOnUiThread(()->{if(!closed)setBuiltInBusy(false,resultText);});
        },"BuiltInROM").start();
    }
    void setBusy(boolean busy,String message){
        running=busy;
        if(downloadButton!=null)downloadButton.setEnabled(!busy);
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
                case VERIFIED: msg="Verified · Build 20030. Choose New VM -> Local in VMOS+."; break;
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
    /** Read-only Pre-Flight Check. Runs on a background thread because hashing the built-in ROM takes a few seconds. */
    void runPreFlight(){
        if(preflightRunning)return;
        preflightRunning=true;
        if(preflight!=null)preflight.setEnabled(false);
        if(preflightStatus!=null)preflightStatus.setText(bundle.romEmbedded?"Checking the phone and verifying the built-in ROM…  0%":"Checking the phone…");
        final BundleConfig b=bundle;
        new Thread(()->{
            String[] rom;
            BugReport report;
            try{
                rom=HostSelfCheck.verifyEmbeddedRom(this,b,pct->runOnUiThread(()->{
                    if(!closed && preflightStatus!=null)preflightStatus.setText("Checking the phone and verifying the built-in ROM…  "+pct+"%");
                }));
                report=HostSelfCheck.run(this,b,rom);
            }catch(RuntimeException e){
                report=new BugReport("DreamOS Pre-Flight Check");
                report.add(BugReport.WARN,"Pre-Flight Check","could not finish: "+e.getClass().getSimpleName());
            }
            final BugReport done=report;
            runOnUiThread(()->{
                preflightRunning=false;
                if(closed)return;
                if(preflight!=null)preflight.setEnabled(true);
                if(preflightStatus!=null)preflightStatus.setText("Last result: "+done.summary());
                HostSelfCheck.showResult(this,done,this::runPreFlight);
            });
        },"DreamPreFlight").start();
    }
    void discard(){if(recovered!=null){recovered.delete();recovered=null;}}
    @Override protected void onDestroy(){closed=true;cancelling=true;cancellingBuiltIn=true;discard();super.onDestroy();}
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
