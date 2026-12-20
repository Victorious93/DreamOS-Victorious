package dev.victorious.dreamos.home;

import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import android.provider.Telephony;
import android.telecom.TelecomManager;
import android.view.inputmethod.*;
import android.widget.Toast;

/**
 * Default apps: which of the owner's Victorious apps should hold each Android default.
 * Shared by both editions. This class only reads the current holders and opens Android's
 * own settings screens, so Standard never changes a default by itself. Rooted adds an
 * explicit, confirmed root step in rooted/Edition.java that uses {@link #rootCommand}.
 */
final class Defaults {
    static final String BROWSER="com.victorious.browser", SMS="com.victorious.sms",
            KEYBOARD="com.victorious.keyboard", KEYBOARD_DEBUG="com.victorious.keyboard.debug",
            FILES="ai.victorious.filemanager.debug", GPS="com.victorious.gps";
    static final int HOME=0, WEB=1, MESSAGES=2, PHONE=3, INPUT=4, MOCK=5, SLOTS=6;
    static final String[] LABELS={"Home screen","Browser","SMS","Phone","Keyboard","Mock location"};
    private static final String[] ROLES={RoleManager.ROLE_HOME,RoleManager.ROLE_BROWSER,
            RoleManager.ROLE_SMS,RoleManager.ROLE_DIALER,null,null};
    private final Home h;
    private final Fleet fleet;
    Defaults(Home h,Fleet fleet){this.h=h;this.fleet=fleet;}

    boolean installed(String id){
        try{h.getPackageManager().getPackageInfo(id,0);return true;}
        catch(PackageManager.NameNotFoundException e){return false;}
    }
    /** The owner's app for this slot. Home is DreamOS itself. */
    String wanted(int slot){
        switch(slot){
            case HOME:return h.getPackageName();
            case WEB:return BROWSER;
            case MESSAGES:case PHONE:return SMS;
            case INPUT:return installed(KEYBOARD)?KEYBOARD:KEYBOARD_DEBUG;
            default:return GPS;
        }
    }
    /** False where Android in this guest offers no such default (for example SMS without telephony). */
    boolean available(int slot){
        if(ROLES[slot]==null)return true;
        RoleManager roles=h.getSystemService(RoleManager.class);
        return roles!=null && roles.isRoleAvailable(ROLES[slot]);
    }
    private String resolved(Intent intent){
        ResolveInfo info=h.getPackageManager().resolveActivity(intent,PackageManager.MATCH_DEFAULT_ONLY);
        if(info==null||info.activityInfo==null)return null;
        String id=info.activityInfo.packageName;
        return "android".equals(id)?null:id; // "android" is the chooser: no default picked
    }
    String imeId(String id){
        InputMethodManager imm=h.getSystemService(InputMethodManager.class);
        if(imm==null)return null;
        for(InputMethodInfo info:imm.getInputMethodList())
            if(id.equals(info.getPackageName()))return info.getId();
        return null;
    }
    private boolean imeEnabled(String id){
        InputMethodManager imm=h.getSystemService(InputMethodManager.class);
        if(imm==null)return false;
        for(InputMethodInfo info:imm.getEnabledInputMethodList())
            if(id.equals(info.getPackageName()))return true;
        return false;
    }
    /** Package that holds the slot now, or null when none is set or it cannot be read. */
    String current(int slot){
        try{
            switch(slot){
                case HOME:return resolved(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));
                case WEB:return resolved(new Intent(Intent.ACTION_VIEW,Uri.parse("https://example.com/"))
                        .addCategory(Intent.CATEGORY_BROWSABLE));
                case MESSAGES:return Telephony.Sms.getDefaultSmsPackage(h);
                case PHONE:{
                    TelecomManager telecom=h.getSystemService(TelecomManager.class);
                    return telecom==null?null:telecom.getDefaultDialerPackage();
                }
                case INPUT:{
                    String id=Settings.Secure.getString(h.getContentResolver(),Settings.Secure.DEFAULT_INPUT_METHOD);
                    ComponentName ime=id==null?null:ComponentName.unflattenFromString(id);
                    return ime==null?null:ime.getPackageName();
                }
                default:{
                    int uid=h.getPackageManager().getApplicationInfo(GPS,0).uid;
                    AppOpsManager ops=h.getSystemService(AppOpsManager.class);
                    return ops!=null && ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_MOCK_LOCATION,uid,GPS)
                            ==AppOpsManager.MODE_ALLOWED?GPS:null;
                }
            }
        }catch(RuntimeException|PackageManager.NameNotFoundException e){return null;}
    }
    boolean isSet(int slot){return wanted(slot).equals(current(slot));}

    private String label(String id){
        try{return h.getPackageManager().getApplicationLabel(h.getPackageManager().getApplicationInfo(id,0)).toString();}
        catch(PackageManager.NameNotFoundException e){return id;}
    }
    private String state(int slot){
        String want=wanted(slot);
        if(!installed(want))return "Not installed · tap to get it";
        if(!available(slot))return "Not offered by this guest";
        if(isSet(slot))return label(want)+" · default";
        String now=current(slot);
        return label(want)+" · not default"+(now==null?"":" (now "+label(now)+")");
    }
    void show(){
        String[] items=new String[SLOTS+1];
        for(int i=0;i<SLOTS;i++)items[i]=LABELS[i]+"\n"+state(i);
        items[SLOTS]="Files\n"+(installed(FILES)?label(FILES)+" · choose Always when Android asks":"Not installed · tap to get it");
        dev.victorious.tools.Theme.show(dev.victorious.tools.Theme.dialog(h).setTitle("Default apps").setItems(items,(d,i)->choose(i))
            .setNegativeButton("Close",null));
    }
    private void choose(int slot){
        if(slot==SLOTS){
            if(installed(FILES))h.open(h.getPackageManager().getLaunchIntentForPackage(FILES));
            else fleet.offer(FILES);
            return;
        }
        String want=wanted(slot);
        if(!installed(want)){fleet.offer(slot==INPUT?KEYBOARD_DEBUG:want);return;}
        if(!available(slot)){
            Toast.makeText(h,LABELS[slot]+" is not offered by this guest",Toast.LENGTH_LONG).show();return;
        }
        if(isSet(slot)){Toast.makeText(h,label(want)+" is already the default",Toast.LENGTH_SHORT).show();return;}
        switch(slot){
            case HOME:{
                RoleManager roles=h.getSystemService(RoleManager.class);
                try{h.startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME),Home.ROLE_REQUEST);}
                catch(RuntimeException e){h.open(new Intent(Settings.ACTION_HOME_SETTINGS));}
                break;
            }
            case INPUT:
                if(!imeEnabled(want))guide("Turn on "+label(want)+" in the keyboard list, then come back and tap Keyboard again.",
                        new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
                else{
                    InputMethodManager imm=h.getSystemService(InputMethodManager.class);
                    if(imm!=null)imm.showInputMethodPicker();
                }
                break;
            case MOCK:
                guide("In Developer options choose Select mock location app → "+label(want)
                        +". Every app in this guest then sees the mock location while VictorGPS runs, and apps can detect it."
                        +" Turn on Developer options first if it is hidden.",
                        new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
                break;
            default:
                guide("Open "+LABELS[slot]+" and choose "+label(want)+".",
                        new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
        }
    }
    private void guide(String message,Intent settings){
        dev.victorious.tools.Theme.show(dev.victorious.tools.Theme.dialog(h).setTitle("Set default").setMessage(message)
            .setPositiveButton("Open settings",(d,w)->h.open(settings))
            .setNegativeButton("Cancel",null));
    }

    /**
     * Shell command that makes the owner's app the default for one slot, or null when the
     * slot cannot be set that way. Package names are constants or come from the package
     * manager and are checked before use, so nothing user-typed reaches the shell.
     */
    String rootCommand(int slot,int user){
        String want=wanted(slot);
        if(!installed(want)||!available(slot)||!want.matches("[A-Za-z0-9._]+"))return null;
        String u=" --user "+user+" ";
        if(ROLES[slot]!=null)return "cmd role add-role-holder"+u+ROLES[slot]+" "+want;
        if(slot==INPUT){
            String id=imeId(want);
            if(id==null||!id.matches("[A-Za-z0-9._/]+"))return null;
            return "ime enable"+u+id+" && ime set"+u+id;
        }
        return "appops set"+u+want+" android:mock_location allow";
    }
}
