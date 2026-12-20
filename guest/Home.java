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
    static final int MINT=0xff69f4d8, WHITE=0xfff3f6ff, DIM=0xffadbdd3;
    private final List<ResolveInfo> apps=new ArrayList<>();
    private LinearLayout list;
    private ScrollView scroll;
    private EditText query;
    private final dev.victorious.tools.Export exporter=new dev.victorious.tools.Export(this);
    private final Fleet fleet=new Fleet(this,exporter);
    static final int ROLE_REQUEST=812;
    final Defaults defaults=new Defaults(this,fleet);
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);out.putString("export",exporter.pending());
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==dev.victorious.tools.Export.REQUEST)
            exporter.finish(result==RESULT_OK && data!=null?data.getData():null);
    }
    private final Edition edition=new Edition();
    private TextView summary,storeState;
    private Button play,aurora,fdroid;
    private static final String PLAY="com.android.vending", GMS="com.google.android.gms",
            GSF="com.google.android.gsf", AURORA="com.aurora.store", FDROID="org.fdroid.fdroid";

    void details(String id){
        open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+id)));
    }
    private int availability(String id){
        try{
            ApplicationInfo ai=getPackageManager().getApplicationInfo(id,PackageManager.MATCH_DISABLED_COMPONENTS);
            return ai.enabled && !getPackageManager().isPackageSuspended(id)?2:1;
        }catch(PackageManager.NameNotFoundException|IllegalArgumentException e){return 0;}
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
            new android.app.AlertDialog.Builder(this).setTitle("Set up Google Play")
                .setMessage("Shut down this VM. In VMOS+ open VM settings → Plugins, enable Google Services, wait for installation, save and restart the VM.")
                .setPositiveButton("OK",null).show();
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
        panel.setOrientation(LinearLayout.VERTICAL);panel.setBackground(card(0xff122238));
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
        b.setBackground(card(0xff20324b)); b.setMinHeight(dp(52));
        b.setOnClickListener(action);
        b.setOnTouchListener((v,e)->{v.setAlpha(e.getActionMasked()==MotionEvent.ACTION_DOWN?0.7f:1f);return false;});
        return b;
    }
    void open(Intent i){
        if(i!=null)try{startActivity(i);return;}catch(ActivityNotFoundException|SecurityException ignored){}
        Toast.makeText(this,"Unavailable in this guest",Toast.LENGTH_SHORT).show();
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);if(state!=null)exporter.restore(state.getString("export"));
        scroll=new ScrollView(this);
        scroll.setBackgroundColor(0xff091321);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets p=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(p.left,p.top,p.right,p.bottom);return insets;
        });
        LinearLayout body=new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16),dp(20),dp(16),dp(24));
        scroll.addView(body);
        label(body,"VICTORIOUS   /   "+Edition.NAME,12,MINT).setLetterSpacing(0.14f);
        label(body,"DreamOS",36,WHITE).setTypeface(Typeface.DEFAULT_BOLD);
        summary=label(body,"",14,DIM);
        LinearLayout nav=row(body);
        button(nav,"Settings",v->open(new Intent(Settings.ACTION_SETTINGS)));
        button(nav,"Home app",v->open(new Intent(Settings.ACTION_HOME_SETTINGS)));
        button(row(body),"Control Center",v->dev.victorious.tools.ControlCenter.show(this,Edition.NAME));
        button(row(body),"Default apps   •   Use your Victorious apps",v->defaults.show());
        button(row(body),"Fleet Manager   •   Apps and updates",v->fleet.show());
        LinearLayout stores=panel(body);
        label(stores,"App stores",17,MINT);
        storeState=label(stores,"",14,WHITE);
        play=button(row(stores),"Google Play",v->launchStore(PLAY));
        play.setBackground(card(MINT));play.setTextColor(0xff091321);
        LinearLayout alternatives=row(stores);
        aurora=button(alternatives,"Aurora",v->launchStore(AURORA));
        fdroid=button(alternatives,"F-Droid",v->launchStore(FDROID));
        edition.panel(this,body);
        label(body,"Applications",20,WHITE).setPadding(0,dp(10),0,0);
        query=add(body,new EditText(this),0);query.setSingleLine(true);query.setHint("Search apps");
        query.setTextColor(WHITE);query.setHintTextColor(DIM);query.setTextSize(16);
        query.setPadding(dp(16),dp(13),dp(16),dp(13));query.setBackground(card(0xff14263c));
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
        super.onNewIntent(i);query.setText("");query.clearFocus();scroll.scrollTo(0,0);
    }
    @Override protected void onResume(){
        super.onResume();refreshStores();
        long free=new StatFs(getFilesDir().getPath()).getAvailableBytes();
        summary.setText(String.format(Locale.getDefault(),"Android %s   •   %.1f GiB free",android.os.Build.VERSION.RELEASE,free/1073741824.0));
        apps.clear();
        apps.addAll(getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0));
        apps.removeIf(a->a.activityInfo.packageName.equals(getPackageName())||!a.activityInfo.exported);
        apps.sort(new ResolveInfo.DisplayNameComparator(getPackageManager()));render();
    }
    private void render(){
        list.removeAllViews();
        String needle=query.getText().toString().trim().toLowerCase(Locale.ROOT);
        PackageManager pm=getPackageManager();
        for(ResolveInfo a:apps){
            String title=a.loadLabel(pm).toString();
            ActivityInfo ai=a.activityInfo;
            if(!(title+" "+ai.packageName).toLowerCase(Locale.ROOT).contains(needle))continue;
            TextView item=label(list,title,16,WHITE);
            android.graphics.drawable.Drawable icon=a.loadIcon(pm);
            if(icon!=null){icon.setBounds(0,0,dp(36),dp(36));item.setCompoundDrawablesRelative(icon,null,null,null);}
            item.setCompoundDrawablePadding(dp(14));item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(dp(12),dp(9),dp(12),dp(9));item.setBackground(card(0xff112035));
            item.setOnClickListener(v->open(Intent.makeMainActivity(new ComponentName(ai.packageName,ai.name))));
            item.setOnLongClickListener(v->{edition.appMenu(this,title,ai.packageName);return true;});
        }
        if(list.getChildCount()==0)label(list,"No matching apps",15,DIM);
    }
    @Override protected void onDestroy(){edition.stop();super.onDestroy();}
}
