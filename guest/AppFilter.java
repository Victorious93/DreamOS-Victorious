package dev.victorious.dreamos.home;

import java.util.*;

/**
 * Pure-Java quick-filter logic for the DreamOS Home app list (All / Pinned / Fleet chips).
 * No Android imports, so it is unit-tested on the host JVM by tests/AppFilterTest.java.
 * Read-only: it never changes pins, installs or launches anything.
 */
public final class AppFilter {
    public static final int ALL=0, PINNED=1, FLEET=2;
    public static final int[] CHIPS={ALL,PINNED,FLEET};
    public static final String[] NAMES={"All","Pinned","Fleet"};

    /** Fleet app package IDs, kept in sync with Fleet.APPS (checked by tests). */
    public static final String[] FLEET_PACKAGES={
        "com.victorious.shizukuv","ai.victorious.filemanager.debug","com.victorious.gps",
        "com.termux","com.victorious.victorroot","com.victorious.sms",
        "com.victorious.keyboard.debug","com.victorious.browser","com.victorious.launch",
        "ai.droidcommand.app","com.victorious.mesh"
    };

    private AppFilter(){}

    /** Unknown or out-of-range chip values fall back to All. */
    public static int normalize(int chip){return chip==PINNED||chip==FLEET?chip:ALL;}

    public static String name(int chip){return NAMES[normalize(chip)];}

    /** Trimmed, lower-cased search text; null becomes empty. */
    public static String needle(String query){
        return query==null?"":query.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isFleet(String pkg){
        if(pkg==null)return false;
        for(String f:FLEET_PACKAGES)if(f.equals(pkg))return true;
        return false;
    }

    /** Same rule as the existing search box: label or package name contains the text. */
    public static boolean matchesQuery(String label,String pkg,String query){
        String n=needle(query);
        if(n.isEmpty())return true;
        String hay=((label==null?"":label)+" "+(pkg==null?"":pkg)).toLowerCase(Locale.ROOT);
        return hay.contains(n);
    }

    /** True when the app belongs to the chip's group (ignores the search text). */
    public static boolean inChip(int chip,String pkg,Collection<String> pinned){
        switch(normalize(chip)){
            case PINNED:return pkg!=null&&pinned!=null&&pinned.contains(pkg);
            case FLEET:return isFleet(pkg);
            default:return true;
        }
    }

    public static boolean visible(int chip,String label,String pkg,String query,Collection<String> pinned){
        return inChip(chip,pkg,pinned)&&matchesQuery(label,pkg,query);
    }

    /**
     * Indexes of the apps to show, in the given order. {@code labels} may be null or shorter
     * than {@code packages}; missing labels fall back to the package name. Null entries are skipped.
     */
    public static List<Integer> select(int chip,List<String> packages,List<String> labels,String query,Collection<String> pinned){
        List<Integer> out=new ArrayList<>();
        if(packages==null)return out;
        for(int i=0;i<packages.size();i++){
            String pkg=packages.get(i);
            if(pkg==null)continue;
            String label=labels!=null&&i<labels.size()&&labels.get(i)!=null?labels.get(i):pkg;
            if(visible(chip,label,pkg,query,pinned))out.add(i);
        }
        return out;
    }

    /** How many apps the chip shows with the current search text (used for the chip label). */
    public static int count(int chip,List<String> packages,List<String> labels,String query,Collection<String> pinned){
        return select(chip,packages,labels,query,pinned).size();
    }

    /** How many apps belong to the chip's group, ignoring the search text. */
    public static int groupSize(int chip,List<String> packages,Collection<String> pinned){
        if(packages==null)return 0;
        int n=0;
        for(String pkg:packages)if(pkg!=null&&inChip(chip,pkg,pinned))n++;
        return n;
    }

    public static String chipLabel(int chip,int count){
        return name(chip)+" ("+Math.max(0,count)+")";
    }

    /** Count line under the chips, e.g. "12 apps", "3 of 5 Fleet apps match "vic"". */
    public static String countLine(int chip,int shown,int groupSize,int total,String query){
        int c=normalize(chip);
        String typed=query==null?"":query.trim();
        String scope=c==ALL?"":" "+NAMES[c];
        String base;
        if(needle(query).isEmpty()){
            int n=c==ALL?total:groupSize;
            base=n+(n==1?scope+" app":scope+" apps");
        }else{
            int of=c==ALL?total:groupSize;
            base=shown+" of "+of+scope+" apps match \""+typed+"\"";
        }
        return base;
    }

    /** Dark-neon empty state text when the current chip and search show nothing. */
    public static String emptyMessage(int chip,int groupSize,String query){
        int c=normalize(chip);
        boolean searching=!needle(query).isEmpty();
        if(c==PINNED&&groupSize<=0)return "No pinned apps yet — long-press any app to pin";
        if(c==FLEET&&groupSize<=0)return "No Fleet apps installed yet — open Fleet Manager to install them";
        if(searching){
            String typed=query.trim();
            if(c==PINNED)return "No pinned apps match \""+typed+"\"";
            if(c==FLEET)return "No Fleet apps match \""+typed+"\"";
            return "No apps match \""+typed+"\"";
        }
        return c==ALL?"No apps found":"No "+NAMES[c]+" apps to show";
    }
}
