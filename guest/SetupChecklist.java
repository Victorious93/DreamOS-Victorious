package dev.victorious.dreamos.home;

/**
 * Live first-boot Setup Checklist for DreamOS Home. Pure Java (no Android classes) so every
 * checklist state can be unit tested on the host JVM. Home.java gathers the live facts
 * read-only (default home, store availability, installed fleet apps, whether Bug Test ran)
 * and renders the rows; nothing here changes settings or runs anything.
 */
public final class SetupChecklist {
    public static final int HOME=0, STORE=1, FLEET=2, BUGTEST=3, STEPS=4;
    public static final String[] TITLES={
        "DreamOS Home set as default launcher",
        "Google Play / Store ready",
        "Core Fleet apps installed",
        "Run Bug Test"
    };
    public static final String[] ACTIONS={"Default apps","App stores","Fleet Manager","Bug Test"};

    private SetupChecklist(){}

    /** Core fleet apps bundled with each edition (Standard has no VictorSuite/VictorRoot). */
    public static String[] coreFleet(boolean rooted){
        if(rooted)return new String[]{"com.victorious.shizukuv","ai.victorious.filemanager.debug",
            "com.victorious.gps","com.victorious.sms","com.victorious.keyboard.debug",
            "com.termux","com.victorious.victorroot"};
        return new String[]{"com.victorious.shizukuv","ai.victorious.filemanager.debug",
            "com.victorious.gps","com.victorious.sms","com.victorious.keyboard.debug"};
    }

    /** Victorious Keyboard may be installed as the release or the debug package. */
    public static boolean isKeyboard(String id){
        return "com.victorious.keyboard.debug".equals(id)||"com.victorious.keyboard".equals(id);
    }

    public static boolean[] evaluate(boolean homeDefault,boolean storeReady,int fleetInstalled,int fleetTotal,boolean bugTestRun){
        int total=Math.max(0,fleetTotal);
        int installed=Math.max(0,Math.min(fleetInstalled,total));
        return new boolean[]{homeDefault,storeReady,total>0&&installed>=total,bugTestRun};
    }

    public static int ready(boolean[] done){
        if(done==null)return 0;
        int n=0;
        for(int i=0;i<Math.min(done.length,STEPS);i++)if(done[i])n++;
        return n;
    }

    public static boolean allReady(boolean[] done){return ready(done)==STEPS;}

    public static String progress(boolean[] done){return ready(done)+"/"+STEPS+" ready";}

    /** Progress bar drawn with block characters, e.g. "▰▰▱▱". */
    public static String bar(boolean[] done){
        int n=ready(done);
        StringBuilder b=new StringBuilder();
        for(int i=0;i<STEPS;i++)b.append(i<n?'\u25B0':'\u25B1');
        return b.toString();
    }

    public static String fleetDetail(int installed,int total){
        int t=Math.max(0,total);
        int i=Math.max(0,Math.min(installed,t));
        return i+"/"+t+" installed";
    }

    public static String rowText(int step,boolean done,String detail){
        String title=step>=0&&step<STEPS?TITLES[step]:"";
        String extra=detail==null||detail.isEmpty()?"": "  ·  "+detail;
        return (done?"✓  ":"○  ")+title+extra;
    }

    /**
     * Whether the card body is shown. mode: "auto" (default: open until everything is ready,
     * then collapses), "open" (owner expanded it) or "closed" (owner collapsed it).
     */
    public static boolean expanded(String mode,boolean[] done){
        if("open".equals(mode))return true;
        if("closed".equals(mode))return false;
        return !allReady(done);
    }

    public static String toggleLabel(boolean expanded){return expanded?"Collapse":"Expand";}
}
