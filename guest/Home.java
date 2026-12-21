package dev.victorious.dreamos.home;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.StatFs;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;

import java.util.*;


public final class Home extends Activity {
    static final int MINT=dev.victorious.tools.Theme.CYAN, WHITE=dev.victorious.tools.Theme.TEXT, DIM=dev.victorious.tools.Theme.DIM,
            MAGENTA=dev.victorious.tools.Theme.MAGENTA, BG=dev.victorious.tools.Theme.BG;
    private final List<ResolveInfo> apps=new ArrayList<>();
    private LinearLayout list;
    private ScrollView scroll;
    private EditText query;
    private final dev.victorious.tools.Export exporter=new dev.victorious.tools.Export(this);
    final Fleet fleet=new Fleet(this,exporter);
    static final int ROLE_REQUEST=812;
    final Defaults defaults=new Defaults(this,fleet);
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);out.putString("export",exporter.pending());
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if((code==SAVE_PINS||code==LOAD_PINS)&&result==RESULT_OK&&data!=null)
            transferLayout(code==SAVE_PINS,data.getData());
        if(code==dev.victorious.tools.Export.REQUEST)
            exporter.finish(result==RESULT_OK && data!=null?data.getData():null);
    }
    private final Edition edition=new Edition();
    private TextView summary,storeState,appCount;
    private static final String PREFS="dreamos_home";
    private SharedPreferences prefs;
    private PinStore pins=new PinStore();
    private int chip=AppFilter.ALL;
    private final TextView[] chipViews=new TextView[AppFilter.CHIPS.length];
    private LinearLayout checklistCard,checklistBody;
    private TextView checklistProgress,checklistBar;
    private Button checklistToggle,checklistHide;
    private Button play,aurora,fdroid;
    private static final String PLAY="com.android.vending", GMS="com.google.android.gms",
            GSF="com.google.android.gsf", AURORA="com.aurora.store", FDROID="org.fdroid.fdroid";

    void details(String id){
        open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+id)));
    }
    private int availability(String id){
        try{
            ApplicationInfo ai=getPackageManager().getApplicationInfo(id,PackageManager.MATCH_DISABLED_COMPONENTS);
            boolean suspended=false;
            // isPackageSuspended can throw SecurityException or IllegalArgumentException on some builds.
            try{suspended=getPackageManager().isPackageSuspended(id);}catch(PackageManager.NameNotFoundException|RuntimeException ignored){}
            return ai.enabled && !suspended?2:1;
        }catch(PackageManager.NameNotFoundException|RuntimeException e){return 0;}
    }
    private void launchStore(String id){
        int state=availability(id);
        if(state==1){details(id);return;}
        if(state==2){
            Intent i=getPackageManager().getLaunchIntentForPackage(id);
            if(i!=null)open(i); else details(id);
            return;
        }
        if(PLAY.equals(id)){
            dev.victorious.tools.Theme.show(dev.victorious.tools.Theme.dialog(this).setTitle("Set up Google Play")
                .setMessage("Shut down this VM. In VMOS+ open VM settings → Plugins, enable Google Services, wait for installation, save and restart the VM.")
                .setPositiveButton("OK",null));
        }else{
            open(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://f-droid.org/packages/"+id+"/")));
        }
    }
    private String action(String id,String name){
        switch(availability(id)){
            case 2:return name;
            case 1:return "Manage "+name;
            default:return "Get "+name;
        }
    }
    private void refreshStores(){
        String[] names={"Play Store","Play Services","Google Services Framework"};
        String[] ids={PLAY,GMS,GSF};
        StringBuilder issues=new StringBuilder();
        for(int i=0;i<ids.length;i++){
            int state=availability(ids[i]);
            if(state!=2){
                if(issues.length()>0)issues.append("\n");
                issues.append(names[i]).append(state==0?" missing":" disabled or suspended");
            }
        }
        storeState.setText(issues.length()==0?"Google components installed. Open Play to sign in and test a download.":issues.toString());
        play.setText(availability(PLAY)==0?"Set up Google Play":action(PLAY,"Google Play"));
        aurora.setText(action(AURORA,"Aurora"));
        fdroid.setText(action(FDROID,"F-Droid"));
    }
    LinearLayout panel(LinearLayout body){
        LinearLayout panel=add(body,new LinearLayout(this),0);
        panel.setOrientation(LinearLayout.VERTICAL);panel.setBackground(neonCard(0xff122238, dev.victorious.tools.Theme.LINE));
        panel.setPadding(dp(12),dp(9),dp(12),dp(9));
        return panel;
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable card(int color){
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(15));
        return shape;
    }
    private GradientDrawable neonCard(int fill,int stroke){
        GradientDrawable shape=card(fill);
        shape.setStroke(Math.max(1,dp(1)),stroke);
        return shape;
    }
    /** Status pill used in the header. */
    TextView pill(LinearLayout parent,String text,int color){
        TextView t=dev.victorious.tools.Theme.pill(this,text,color);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);
        p.setMargins(dp(3),dp(4),dp(3),dp(4));
        parent.addView(t,p);
        return t;
    }
    private <T extends View> T add(LinearLayout parent,T v,int weight){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(weight==0?-1:0,-2,weight);
        p.setMargins(dp(3),dp(4),dp(3),dp(4));
        parent.addView(v,p);
        return v;
    }
    TextView label(LinearLayout parent,String text,int size,int color){
        TextView v=add(parent,new TextView(this),0);
        v.setText(text); v.setTextSize(size); v.setTextColor(color);
        return v;
    }
    LinearLayout row(LinearLayout parent){
        return add(parent,new LinearLayout(this),0);
    }
    Button button(LinearLayout parent,String text,View.OnClickListener action){
        Button b=add(parent,new Button(this),1);
        b.setAllCaps(false); b.setText(text); b.setTextSize(14); b.setTextColor(WHITE);
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x4400e5ff),neonCard(0xff16213a,0xff2a3a5c),null)); b.setMinHeight(dp(52));
        b.setPadding(dp(10),dp(8),dp(10),dp(8));
        b.setOnClickListener(action);
        b.setOnTouchListener((v,e)->{v.setAlpha(e.getActionMasked()==MotionEvent.ACTION_DOWN?0.7f:1f);return false;});
        return b;
    }
    void open(Intent i){
        if(i!=null)try{startActivity(i);return;}catch(RuntimeException ignored){}
        Toast.makeText(this,"Unavailable in this guest",Toast.LENGTH_SHORT).show();
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);if(state!=null)exporter.restore(state.getString("export"));
        prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
        try{pins=PinStore.decode(prefs.getString("pins",null));}catch(RuntimeException ignored){pins=new PinStore();}
        scroll=new ScrollView(this);
        scroll.setBackgroundColor(BG);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets p=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(p.left,p.top,p.right,p.bottom);return insets;
        });
        LinearLayout body=new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16),dp(20),dp(16),dp(24));
        scroll.addView(body);
        label(body,"VICTORIOUS   /   DREAMOS HOME",12,MINT).setLetterSpacing(0.14f);
        label(body,"DreamOS",36,WHITE).setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout pills=row(body);
        pill(pills,"ROOTED".equals(Edition.NAME)?"ROOTED · MAGISK":"STANDARD · NO ROOT","ROOTED".equals(Edition.NAME)?MAGENTA:MINT);
        pill(pills,"ANDROID "+android.os.Build.VERSION.RELEASE+" · API "+android.os.Build.VERSION.SDK_INT,DIM);
        summary=label(body,"",14,DIM);
        LinearLayout nav=row(body);
        button(nav,"Settings",v->open(new Intent(Settings.ACTION_SETTINGS)));
        button(nav,"Home app",v->open(new Intent(Settings.ACTION_HOME_SETTINGS)));
        LinearLayout tools=row(body);
        button(tools,"Control Center",v->dev.victorious.tools.ControlCenter.show(this,Edition.NAME));
        Button bug=button(tools,"Bug Test",v->showBugTest());
        bug.setTextColor(MAGENTA);
        bug.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x44ff2bd6),neonCard(0xff1a1230,0xff5a2070),null));
        button(row(body),"Default apps   •   Use your Victorious apps",v->defaults.show());
        button(row(body),"Pinned apps   •   Back up or restore",v->pinOptions());
        button(row(body),"Fleet Manager   •   Apps and updates",v->fleet.show());
        buildChecklist(body);
        LinearLayout stores=panel(body);
        label(stores,"App stores",17,MINT);
        storeState=label(stores,"",14,WHITE);
        play=button(row(stores),"Google Play",v->launchStore(PLAY));
        play.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x440b0f1a),card(MINT),null));play.setTextColor(BG);play.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout alternatives=row(stores);
        aurora=button(alternatives,"Aurora",v->launchStore(AURORA));
        fdroid=button(alternatives,"F-Droid",v->launchStore(FDROID));
        edition.panel(this,body);
        label(body,"Applications",20,WHITE).setPadding(0,dp(10),0,0);
        query=add(body,new EditText(this),0);query.setSingleLine(true);query.setHint("Search apps");
        query.setTextColor(WHITE);query.setHintTextColor(DIM);query.setTextSize(16);
        query.setPadding(dp(16),dp(13),dp(16),dp(13));query.setBackground(neonCard(0xff121a2b,dev.victorious.tools.Theme.LINE));
        buildChips(body);
        appCount=label(body,"",13,DIM);
        list=add(body,new LinearLayout(this),0);list.setOrientation(LinearLayout.VERTICAL);
        query.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){render();}
        });
        setContentView(scroll);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    }
    @Override protected void onNewIntent(Intent i){
        super.onNewIntent(i);query.setText("");query.clearFocus();chip=AppFilter.ALL;scroll.scrollTo(0,0);
    }
    @Override protected void onResume(){
        super.onResume();refreshStores();refreshChecklist();
        long free=0;
        try{free=new StatFs(getFilesDir().getPath()).getAvailableBytes();}catch(RuntimeException ignored){}
        summary.setText(String.format(Locale.getDefault(),"Android %s   •   %.1f GiB free",android.os.Build.VERSION.RELEASE,free/1073741824.0));
        apps.clear();
        apps.addAll(getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0));
        apps.removeIf(a->a==null||a.activityInfo==null||a.activityInfo.packageName==null
                ||a.activityInfo.packageName.equals(getPackageName())||!a.activityInfo.exported);
        apps.sort(new ResolveInfo.DisplayNameComparator(getPackageManager()));render();
    }
    private void render(){
        list.removeAllViews();
        String typed=query.getText().toString().trim();
        PackageManager pm=getPackageManager();
        List<String> packages=new ArrayList<>();
        List<String> titles=new ArrayList<>();
        for(ResolveInfo a:apps){
            CharSequence loaded=a.loadLabel(pm);
            packages.add(a.activityInfo.packageName);
            titles.add(loaded==null||loaded.length()==0?a.activityInfo.packageName:loaded.toString());
        }
        List<String> pinnedList=pins.list();
        chip=AppFilter.normalize(chip);
        updateChips(packages,titles,typed,pinnedList);
        int pinnedShown=0,shown=0;
        List<Integer> order=pins.order(packages);
        int pinnedPresent=pins.pinnedPresent(packages);
        boolean headerAll=false;
        for(int index:order){
            ResolveInfo a=apps.get(index);
            ActivityInfo ai=a.activityInfo;
            String title=titles.get(index);
            if(!AppFilter.visible(chip,title,ai.packageName,typed,pinnedList))continue;
            boolean pinned=pins.isPinned(ai.packageName);
            if(pinned&&pinnedShown==0&&chip!=AppFilter.PINNED)sectionHeader("★  PINNED",MAGENTA);
            if(!pinned&&pinnedShown>0&&!headerAll){sectionHeader("ALL APPS",MINT);headerAll=true;}
            if(pinned)pinnedShown++;
            shown++;
            TextView item=label(list,(pinned?"★  ":"")+title,16,WHITE);
            android.graphics.drawable.Drawable icon=a.loadIcon(pm);
            if(icon!=null){icon.setBounds(0,0,dp(36),dp(36));item.setCompoundDrawablesRelative(icon,null,null,null);}
            item.setCompoundDrawablePadding(dp(14));item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(dp(12),dp(9),dp(12),dp(9));
            item.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(pinned?0x44ff2bd6:0x4400e5ff),
                neonCard(pinned?0xff1a1230:0xff111827,pinned?0xff5a2070:dev.victorious.tools.Theme.LINE),null));
            item.setOnClickListener(v->open(Intent.makeMainActivity(new ComponentName(ai.packageName,ai.name))));
            item.setOnLongClickListener(v->{appMenu(title,ai.packageName);return true;});
        }
        if(shown==0){
            TextView empty=label(list,AppFilter.emptyMessage(chip,AppFilter.groupSize(chip,packages,pinnedList),typed),15,DIM);
            empty.setPadding(dp(14),dp(14),dp(14),dp(14));
            empty.setBackground(neonCard(0xff111827,chip==AppFilter.PINNED?0xff5a2070:dev.victorious.tools.Theme.LINE));
        }
        if(appCount!=null){
            String base=AppFilter.countLine(chip,shown,AppFilter.groupSize(chip,packages,pinnedList),apps.size(),typed);
            appCount.setText(pinnedPresent>0?base+"   •   "+pinnedPresent+" pinned   •   hold an app to pin":base+"   •   hold an app to pin");
        }
    }

    // ---- Quick-filter chips (All / Pinned / Fleet) ------------------------------------------

    /** Horizontal dark-neon chip row right under the search box. */
    private void buildChips(LinearLayout body){
        HorizontalScrollView strip=add(body,new HorizontalScrollView(this),0);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setBackgroundColor(BG);
        strip.setFillViewport(false);
        LinearLayout rowChips=new LinearLayout(this);
        rowChips.setOrientation(LinearLayout.HORIZONTAL);
        strip.addView(rowChips);
        for(int c:AppFilter.CHIPS){
            final int which=c;
            TextView t=new TextView(this);
            t.setText(AppFilter.chipLabel(c,0));t.setTextSize(14);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(16),dp(9),dp(16),dp(9));
            t.setMinHeight(dp(44));
            t.setClickable(true);t.setFocusable(true);
            t.setOnClickListener(v->{chip=which;render();});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);
            lp.setMargins(dp(3),dp(4),dp(6),dp(4));
            rowChips.addView(t,lp);
            chipViews[c]=t;
        }
    }

    private void updateChips(List<String> packages,List<String> titles,String typed,List<String> pinnedList){
        for(int c:AppFilter.CHIPS){
            TextView t=chipViews[c];
            if(t==null)continue;
            boolean active=c==chip;
            int accent=c==AppFilter.PINNED?MAGENTA:MINT;
            t.setText(AppFilter.chipLabel(c,AppFilter.count(c,packages,titles,typed,pinnedList)));
            t.setTextColor(active?BG:WHITE);
            t.setTypeface(active?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
            GradientDrawable shape=active?card(accent):neonCard(BG,dev.victorious.tools.Theme.LINE);
            t.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(c==AppFilter.PINNED?0x44ff2bd6:0x4400e5ff),shape,null));
            t.setSelected(active);
            t.setContentDescription(t.getText()+(active?", selected":"")+". Filter apps");
        }
    }

    private void sectionHeader(String text,int color){
        TextView h=label(list,text,12,color);
        h.setLetterSpacing(0.14f);h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setPadding(dp(6),dp(10),0,dp(2));
    }

    private static final int SAVE_PINS=921, LOAD_PINS=922;
    private boolean transferring;
    private void pinOptions(){
        if(transferring){toast("A layout transfer is in progress");return;}
        dev.victorious.tools.Theme.show(dev.victorious.tools.Theme.dialog(this)
            .setTitle("Pinned apps")
            .setMessage("Save the order of your pinned apps or restore it in either edition. The file lists package names only. It contains no apps, data or permissions.")
            .setPositiveButton("Back up",(d,w)->pickLayout(true))
            .setNeutralButton("Restore",(d,w)->pickLayout(false))
            .setNegativeButton("Cancel",null));
    }
    private void pickLayout(boolean save){
        if(save&&pins.isEmpty()){toast("Hold an app and choose Pin to Top first");return;}
        Intent i=new Intent(save?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType(save?"application/octet-stream":"*/*");
        if(save)i.putExtra(Intent.EXTRA_TITLE,"DreamOS-"+Edition.NAME+".pins");
        try{startActivityForResult(i,save?SAVE_PINS:LOAD_PINS);}
        catch(RuntimeException e){toast("No document picker is available");}
    }
    private void transferLayout(boolean save,android.net.Uri uri){
        if(transferring||uri==null||!"content".equals(uri.getScheme()))return;
        transferring=true;
        PinStore snapshot=PinStore.decode(pins.encode());
        new Thread(()->{
            try{
                if(save){
                    byte[] data=PinBackup.pack(snapshot);
                    try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                        if(out==null)throw new java.io.IOException();
                        out.write(data);
                    }
                }
                final PinStore restored;
                try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
                    restored=PinBackup.read(in);
                }
                if(save&&!snapshot.list().equals(restored.list()))throw new java.io.IOException();
                runOnUiThread(()->{
                    transferring=false;
                    if(isDestroyed()||isFinishing())return;
                    if(save)toast("Saved and verified "+snapshot.size()+" pins");
                    else previewLayout(restored);
                });
            }catch(java.io.IOException | RuntimeException e){
                runOnUiThread(()->{
                    transferring=false;
                    if(!isDestroyed()&&!isFinishing())toast(save?"Could not verify the backup. Retry in Downloads.":"Choose a valid DreamOS .pins file. Your pins are unchanged.");
                });
            }
        },"DreamLayout").start();
    }
    private void previewLayout(PinStore incoming){
        Set<String> visible=new HashSet<>();
        for(ResolveInfo a:apps)visible.add(a.activityInfo.packageName);
        StringBuilder message=new StringBuilder("Replace "+pins.size()+" current pins with "+incoming.size()+"? Missing apps stay hidden until installed.\n");
        for(String id:incoming.list())message.append("\n").append(id).append(visible.contains(id)?"":" (missing)");
        dev.victorious.tools.Theme.show(dev.victorious.tools.Theme.dialog(this)
            .setTitle("Restore pinned apps?").setMessage(message)
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Replace pins",(d,w)->{
                prefs.edit().putString("pins",incoming.encode()).apply();
                pins=incoming;
                chip=AppFilter.ALL;
                query.setText("");
                render();
                toast("Restored "+pins.size()+" pins");
            }));
    }

    private void savePins(){
        if(prefs==null)return;
        try{prefs.edit().putString("pins",pins.encode()).apply();}catch(RuntimeException ignored){}
    }

    /**
     * Long-press menu shared by both editions: open, pin/unpin and reorder pinned apps, app info,
     * plus the edition's own entry (Standard: app info only; Rooted: the existing Magisk access help).
     */
    void appMenu(String title,String id){
        boolean pinned=pins.isPinned(id);
        List<String> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        labels.add("Open");actions.add(()->{
            Intent i=getPackageManager().getLaunchIntentForPackage(id);
            if(i!=null)open(i);else details(id);
        });
        if(pinned){
            labels.add("Unpin");actions.add(()->{pins.unpin(id);savePins();render();toast(title+" unpinned");});
            if(pins.indexOf(id)>0){
                labels.add("Move up");actions.add(()->{pins.moveUp(id);savePins();render();});
                labels.add("Move to top");actions.add(()->{pins.moveToTop(id);savePins();render();});
            }
            if(pins.indexOf(id)<pins.size()-1){
                labels.add("Move down");actions.add(()->{pins.moveDown(id);savePins();render();});
            }
        }else{
            labels.add("Pin to Top");actions.add(()->{
                if(pins.pinTop(id)){savePins();render();toast(title+" pinned to the top");}
                else toast(pins.size()>=PinStore.MAX_PINS?"Pinned list is full ("+PinStore.MAX_PINS+")":"Could not pin this app");
            });
        }
        labels.add("App info");actions.add(()->details(id));
        if("ROOTED".equals(Edition.NAME)){
            labels.add("Root access help");actions.add(()->edition.appMenu(this,title,id));
        }
        dev.victorious.tools.Theme.show(dev.victorious.tools.Theme.dialog(this).setTitle((pinned?"★  ":"")+title)
            .setItems(labels.toArray(new String[0]),(d,w)->{if(w>=0&&w<actions.size())actions.get(w).run();})
            .setNegativeButton("Cancel",null));
    }
    private void toast(String text){Toast.makeText(this,text,Toast.LENGTH_SHORT).show();}

    // ---- Setup Checklist -----------------------------------------------------------------

    private void buildChecklist(LinearLayout body){
        checklistCard=panel(body);
        checklistCard.setBackground(neonCard(0xff121a2b,MAGENTA));
        LinearLayout head=row(checklistCard);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=add(head,new TextView(this),1);
        title.setText("SETUP CHECKLIST");title.setTextSize(13);title.setTextColor(MAGENTA);
        title.setLetterSpacing(0.14f);title.setTypeface(Typeface.DEFAULT_BOLD);
        checklistProgress=add(head,new TextView(this),0);
        checklistProgress.setTextSize(13);checklistProgress.setTextColor(MINT);checklistProgress.setTypeface(Typeface.DEFAULT_BOLD);
        checklistProgress.setPadding(dp(8),0,dp(4),0);
        checklistBar=label(checklistCard,"",16,MINT);
        checklistBody=add(checklistCard,new LinearLayout(this),0);
        checklistBody.setOrientation(LinearLayout.VERTICAL);
        LinearLayout controls=row(checklistCard);
        checklistToggle=button(controls,"Collapse",v->{
            boolean open=checklistBody.getVisibility()==View.VISIBLE;
            setPref("checklist_mode",open?"closed":"open");
            refreshChecklist();
        });
        checklistHide=button(controls,"Hide",v->{
            setPref("checklist_hidden","1".equals(pref("checklist_hidden","0"))?"0":"1");
            refreshChecklist();
        });
    }
    private String pref(String key,String def){
        if(prefs==null)return def;
        try{String v=prefs.getString(key,def);return v==null?def:v;}catch(RuntimeException e){return def;}
    }
    private void setPref(String key,String value){
        if(prefs==null)return;
        try{prefs.edit().putString(key,value).apply();}catch(RuntimeException ignored){}
    }
    private boolean installedEnabled(String id){
        return availability(id)==2;
    }
    private int[] fleetCore(){
        String[] core=SetupChecklist.coreFleet("ROOTED".equals(Edition.NAME));
        int installed=0;
        for(String id:core){
            boolean ok=installedEnabled(id);
            if(!ok&&SetupChecklist.isKeyboard(id))ok=installedEnabled("com.victorious.keyboard");
            if(ok)installed++;
        }
        return new int[]{installed,core.length};
    }
    private void refreshChecklist(){
        if(checklistCard==null||checklistBody==null)return;
        boolean hidden="1".equals(pref("checklist_hidden","0"));
        ViewGroup head=(ViewGroup)checklistProgress.getParent();
        for(int i=0;i<head.getChildCount();i++)head.getChildAt(i).setVisibility(hidden?View.GONE:View.VISIBLE);
        checklistBar.setVisibility(hidden?View.GONE:View.VISIBLE);
        checklistToggle.setVisibility(hidden?View.GONE:View.VISIBLE);
        checklistHide.setText(hidden?"Show Setup Checklist":"Hide");
        if(hidden){checklistBody.setVisibility(View.GONE);return;}
        boolean home=false;
        try{home=getPackageName().equals(defaults.current(Defaults.HOME));}catch(RuntimeException ignored){}
        int play=availability(PLAY);
        boolean store=play==2||availability(AURORA)==2||availability(FDROID)==2;
        String storeDetail=play==2?"Google Play ready":store?"Aurora / F-Droid ready":play==1?"Google Play disabled":"not set up";
        int[] core=fleetCore();
        boolean bug="1".equals(pref("bugtest_run","0"));
        boolean[] done=SetupChecklist.evaluate(home,store,core[0],core[1],bug);
        checklistProgress.setText(SetupChecklist.progress(done));
        checklistProgress.setTextColor(SetupChecklist.allReady(done)?dev.victorious.tools.Theme.OK:MINT);
        checklistBar.setText(SetupChecklist.bar(done)+(SetupChecklist.allReady(done)?"   All set":""));
        boolean open=SetupChecklist.expanded(pref("checklist_mode","auto"),done);
        checklistBody.removeAllViews();
        checklistBody.setVisibility(open?View.VISIBLE:View.GONE);
        checklistToggle.setText(SetupChecklist.toggleLabel(open));
        if(!open)return;
        String[] details={home?"DreamOS is your home screen":"tap to choose DreamOS",storeDetail,
            SetupChecklist.fleetDetail(core[0],core[1]),bug?"done":"tap to run"};
        Runnable[] taps={()->defaults.show(),()->showStores(),()->fleet.show(),()->showBugTest()};
        for(int i=0;i<SetupChecklist.STEPS;i++){
            boolean ok=done[i];
            TextView item=label(checklistBody,SetupChecklist.rowText(i,ok,details[i]),14,ok?dev.victorious.tools.Theme.OK:WHITE);
            item.setPadding(dp(10),dp(9),dp(10),dp(9));
            item.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x4400e5ff),neonCard(0xff111827,dev.victorious.tools.Theme.LINE),null));
            Runnable tap=taps[i];
            item.setOnClickListener(v->tap.run());
            item.setContentDescription(SetupChecklist.TITLES[i]+(ok?", ready":", not ready yet")+". Opens "+SetupChecklist.ACTIONS[i]);
        }
    }
    /** Store step: open Google Play when it is ready, otherwise the Google Play setup dialog. */
    private void showStores(){
        if(availability(PLAY)==2){launchStore(PLAY);return;}
        dev.victorious.tools.Theme.show(dev.victorious.tools.Theme.dialog(this).setTitle("App stores")
            .setMessage("Google Play: "+(availability(PLAY)==1?"disabled or suspended":"not installed")
                +"\nAurora Store: "+(availability(AURORA)==2?"ready":"not ready")
                +"\nF-Droid: "+(availability(FDROID)==2?"ready":"not ready")
                +"\n\nShut down this VM. In VMOS+ open VM settings → Plugins, enable Google Services, wait for installation, save and restart the VM. Aurora and F-Droid also work without Google Play.")
            .setPositiveButton("Google Play setup",(d,w)->launchStore(PLAY))
            .setNegativeButton("Close",null));
    }

    /** Called by Control Center (reflection keeps shared code independent of the guest). */
    public void showBugTest(){setPref("bugtest_run","1");SelfCheck.show(this);refreshChecklist();}
    @Override protected void onDestroy(){edition.stop();super.onDestroy();}
}
