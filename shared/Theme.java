package dev.victorious.tools;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;

/**
 * Dark neon fleet theme shared by DreamOS Home (Standard and Rooted) and the host dashboard.
 * Background #0B0F1A, cyan #00E5FF, magenta #FF2BD6. Every dialog is built with the dark
 * platform dialog theme and painted with the DreamOS background, so no dialog, list or
 * picker falls back to a light or white surface.
 */
public final class Theme {
    public static final int BG=0xff0b0f1a, CARD=0xff121a2b, CARD_ALT=0xff16213a, LINE=0xff23304d,
            CYAN=0xff00e5ff, MAGENTA=0xffff2bd6, TEXT=0xfff3f6ff, DIM=0xffadbdd3,
            OK=0xff3dffa8, WARN=0xffffc857, FAIL=0xffff5c7a;
    private Theme(){}

    static float density(Context c){return c.getResources().getDisplayMetrics().density;}
    static int dp(Context c,int n){return Math.round(n*density(c));}

    /** Dark dialog builder. Use this instead of {@code new AlertDialog.Builder(context)}. */
    public static AlertDialog.Builder dialog(Context c){
        return new AlertDialog.Builder(c,android.R.style.Theme_Material_Dialog_Alert);
    }

    public static GradientDrawable panel(Context c,int fill,int stroke){
        GradientDrawable g=new GradientDrawable();
        g.setColor(fill);g.setCornerRadius(dp(c,18));
        if(stroke!=0)g.setStroke(Math.max(1,dp(c,1)),stroke);
        return g;
    }

    /** Small rounded status badge (pill). */
    public static TextView pill(Context c,String text,int color){
        TextView t=new TextView(c);
        t.setText(text);t.setTextColor(color);t.setTextSize(12);
        t.setLetterSpacing(0.08f);
        t.setPadding(dp(c,10),dp(c,4),dp(c,10),dp(c,4));
        GradientDrawable g=new GradientDrawable();
        g.setColor((color&0x00ffffff)|0x22000000);g.setCornerRadius(dp(c,12));
        g.setStroke(Math.max(1,dp(c,1)),(color&0x00ffffff)|0x88000000);
        t.setBackground(g);
        return t;
    }

    /** Shows a dialog and paints it with the DreamOS dark background and neon buttons. */
    public static AlertDialog show(AlertDialog d){
        d.show();
        paint(d);
        return d;
    }
    public static AlertDialog show(AlertDialog.Builder b){return show(b.create());}

    public static void paint(AlertDialog d){
        try{
            Context c=d.getContext();
            if(d.getWindow()!=null)d.getWindow().setBackgroundDrawable(panel(c,BG,LINE));
            int[] ids={AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL};
            int[] colors={CYAN,DIM,MAGENTA};
            for(int i=0;i<ids.length;i++){
                Button b=d.getButton(ids[i]);
                if(b!=null){b.setTextColor(colors[i]);b.setAllCaps(false);}
            }
            if(d.getWindow()!=null)tint(d.getWindow().getDecorView());
            ListView list=d.getListView();
            if(list!=null){
                list.setBackgroundColor(BG);
                list.setCacheColorHint(BG);
                list.setDivider(new ColorDrawable(LINE));
                list.setDividerHeight(Math.max(1,dp(c,1)));
            }
        }catch(RuntimeException ignored){
            // Styling must never crash a dialog; the dark theme is still applied by the builder.
        }
    }

    /** Title and message of framework dialog layouts get the DreamOS text colors. */
    private static void tint(View v){
        if(v instanceof android.widget.TextView && !(v instanceof Button)){
            TextView t=(TextView)v;
            if(t.getId()==android.R.id.message)t.setTextColor(DIM);
            else if("alertTitle".equals(name(t)))t.setTextColor(CYAN);
                }else if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++)tint(g.getChildAt(i));
        }
    }
    private static String name(View v){
        try{return v.getId()==View.NO_ID?"":v.getResources().getResourceEntryName(v.getId());}
        catch(RuntimeException e){return "";}
    }
}
