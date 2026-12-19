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
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

public final class Home extends Activity {
    private static final int MINT=0xff69f4d8, WHITE=0xfff3f6ff, DIM=0xffadbdd3;
    private final List<ResolveInfo> apps=new ArrayList<>();
    private LinearLayout list;
    private ScrollView scroll;
    private EditText query;
    private TextView status,summary;
    private Button check;
    private volatile java.lang.Process probe;
    private volatile boolean closed;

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
    private TextView label(LinearLayout parent,String text,int size,int color){
        TextView v=add(parent,new TextView(this),0);
        v.setText(text); v.setTextSize(size); v.setTextColor(color);
        return v;
    }
    private LinearLayout row(LinearLayout parent){
        return add(parent,new LinearLayout(this),0);
    }
    private Button button(LinearLayout parent,String text,View.OnClickListener action){
        Button b=add(parent,new Button(this),1);
        b.setAllCaps(false); b.setText(text); b.setTextSize(14); b.setTextColor(WHITE);
        b.setBackground(card(0xff20324b)); b.setMinHeight(dp(52));
        b.setOnClickListener(action);
        b.setOnTouchListener((v,e)->{v.setAlpha(e.getActionMasked()==MotionEvent.ACTION_DOWN?0.7f:1f);return false;});
        return b;
    }
    private void open(Intent i){
        if(i!=null)try{startActivity(i);return;}catch(ActivityNotFoundException|SecurityException ignored){}
        Toast.makeText(this,"Unavailable in this guest",Toast.LENGTH_SHORT).show();
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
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
        label(body,"VICTORIOUS   /   GUEST",12,MINT).setLetterSpacing(0.14f);
        label(body,"DreamOS",36,WHITE).setTypeface(Typeface.DEFAULT_BOLD);
        summary=label(body,"",14,DIM);
        LinearLayout nav=row(body);
        button(nav,"Settings",v->open(new Intent(Settings.ACTION_SETTINGS)));
        button(nav,"Home app",v->open(new Intent(Settings.ACTION_HOME_SETTINGS)));
        LinearLayout panel=add(body,new LinearLayout(this),0);
        panel.setOrientation(LinearLayout.VERTICAL);panel.setBackground(card(0xff122238));
        panel.setPadding(dp(12),dp(9),dp(12),dp(9));
        label(panel,"Guest root",17,MINT);
        status=label(panel,"Unchecked. A check requests Magisk access to run id -u once.",14,WHITE);
        LinearLayout controls=row(panel);
        button(controls,"Magisk",v->open(getPackageManager().getLaunchIntentForPackage("com.topjohnwu.magisk")));
        check=button(controls,"Check root",v->verifyRoot());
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
        super.onResume();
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
            item.setOnLongClickListener(v->{open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+ai.packageName)));return true;});
        }
        if(list.getChildCount()==0)label(list,"No matching apps",15,DIM);
    }
    private void verifyRoot(){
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
            if(!closed)runOnUiThread(()->{status.setText(result);check.setEnabled(true);});
        },"GuestRootCheck").start();
    }
    private void stopProbe(){java.lang.Process p=probe;if(p!=null && p.isAlive())p.destroyForcibly();}
    @Override protected void onDestroy(){closed=true;stopProbe();super.onDestroy();}
}
