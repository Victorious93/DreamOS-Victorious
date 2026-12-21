package dev.victorious.dreamos.home;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Pure-JVM unit tests for the DreamOS Home quick-filter chips (All / Pinned / Fleet). */
public final class AppFilterTest {
    private static int passed;
    private static void check(boolean cond,String msg){
        if(!cond)throw new AssertionError(msg);
        passed++;
    }

    private static final List<String> PKGS=Arrays.asList(
        "com.android.settings","com.victorious.gps","com.victorious.shizukuv",
        "org.example.notes","ai.victorious.filemanager.debug","com.victorious.sms");
    private static final List<String> LABELS=Arrays.asList(
        "Settings","VictorGPS","ShizukuV","Notes","VictorFiles","VictorSMS");
    private static final List<String> PINNED=Arrays.asList("org.example.notes","com.victorious.sms","com.gone.app");

    public static void main(String[] args){
        // normalize / names
        check(AppFilter.normalize(AppFilter.ALL)==AppFilter.ALL,"all stays all");
        check(AppFilter.normalize(AppFilter.PINNED)==AppFilter.PINNED,"pinned stays");
        check(AppFilter.normalize(AppFilter.FLEET)==AppFilter.FLEET,"fleet stays");
        check(AppFilter.normalize(-1)==AppFilter.ALL,"negative falls back to all");
        check(AppFilter.normalize(99)==AppFilter.ALL,"large falls back to all");
        check(AppFilter.name(AppFilter.PINNED).equals("Pinned"),"name pinned");
        check(AppFilter.name(42).equals("All"),"name fallback");
        check(AppFilter.CHIPS.length==3&&AppFilter.CHIPS[0]==AppFilter.ALL&&AppFilter.CHIPS[2]==AppFilter.FLEET,"three chips in order");

        // needle / null safety
        check(AppFilter.needle(null).isEmpty(),"null query empty");
        check(AppFilter.needle("  ViC ").equals("vic"),"trim and lowercase");
        check(AppFilter.matchesQuery(null,null,null),"null everything matches empty query");
        check(AppFilter.matchesQuery(null,"com.victorious.gps","GPS"),"null label matches package");
        check(!AppFilter.matchesQuery(null,null,"x"),"null label and package no match");

        // fleet detection
        check(AppFilter.isFleet("com.victorious.gps"),"gps is fleet");
        check(!AppFilter.isFleet("com.android.settings"),"settings not fleet");
        check(!AppFilter.isFleet(null),"null not fleet");
        check(!AppFilter.isFleet("COM.VICTORIOUS.GPS"),"fleet match is exact package id");
        for(String f:AppFilter.FLEET_PACKAGES)check(AppFilter.isFleet(f),"fleet list member "+f);

        // All chip
        check(AppFilter.count(AppFilter.ALL,PKGS,LABELS,null,PINNED)==6,"all count");
        check(AppFilter.count(AppFilter.ALL,PKGS,LABELS,"",PINNED)==6,"all count empty query");
        check(AppFilter.select(AppFilter.ALL,PKGS,LABELS,"victor",PINNED).equals(Arrays.asList(1,2,4,5)),"all search victor");
        check(AppFilter.select(AppFilter.ALL,PKGS,LABELS,"VICTOR",PINNED).equals(Arrays.asList(1,2,4,5)),"search case-insensitive");
        check(AppFilter.select(AppFilter.ALL,PKGS,LABELS,"  settings ",PINNED).equals(Arrays.asList(0)),"search trimmed");
        check(AppFilter.select(AppFilter.ALL,PKGS,LABELS,"example.notes",PINNED).equals(Arrays.asList(3)),"search by package");

        // Pinned chip
        check(AppFilter.count(AppFilter.PINNED,PKGS,LABELS,null,PINNED)==2,"pinned count ignores uninstalled pins");
        check(AppFilter.select(AppFilter.PINNED,PKGS,LABELS,null,PINNED).equals(Arrays.asList(3,5)),"pinned indexes");
        check(AppFilter.select(AppFilter.PINNED,PKGS,LABELS,"sms",PINNED).equals(Arrays.asList(5)),"pinned + search");
        check(AppFilter.select(AppFilter.PINNED,PKGS,LABELS,"settings",PINNED).isEmpty(),"pinned + search no match");
        check(AppFilter.count(AppFilter.PINNED,PKGS,LABELS,null,null)==0,"null pins means none pinned");
        check(AppFilter.count(AppFilter.PINNED,PKGS,LABELS,null,new ArrayList<String>())==0,"empty pins");
        check(AppFilter.groupSize(AppFilter.PINNED,PKGS,PINNED)==2,"pinned group size");

        // Fleet chip
        check(AppFilter.count(AppFilter.FLEET,PKGS,LABELS,null,PINNED)==4,"fleet count");
        check(AppFilter.select(AppFilter.FLEET,PKGS,LABELS,null,PINNED).equals(Arrays.asList(1,2,4,5)),"fleet indexes");
        check(AppFilter.select(AppFilter.FLEET,PKGS,LABELS,"victor",PINNED).equals(Arrays.asList(1,2,4,5)),"fleet + search victor");
        check(AppFilter.select(AppFilter.FLEET,PKGS,LABELS,"shizuku",PINNED).equals(Arrays.asList(2)),"fleet + search shizuku");
        check(AppFilter.select(AppFilter.FLEET,PKGS,LABELS,"notes",PINNED).isEmpty(),"fleet + search notes none");
        check(AppFilter.groupSize(AppFilter.FLEET,PKGS,PINNED)==4,"fleet group size");
        check(AppFilter.groupSize(AppFilter.ALL,PKGS,PINNED)==6,"all group size");

        // null / malformed lists
        check(AppFilter.select(AppFilter.ALL,null,null,null,null).isEmpty(),"null packages");
        check(AppFilter.count(AppFilter.FLEET,null,null,"x",null)==0,"null packages count");
        check(AppFilter.groupSize(AppFilter.ALL,null,null)==0,"null packages group");
        List<String> withNull=new ArrayList<>(Arrays.asList("com.victorious.gps",null,"com.android.settings"));
        check(AppFilter.select(AppFilter.ALL,withNull,null,null,null).equals(Arrays.asList(0,2)),"null package skipped");
        check(AppFilter.select(AppFilter.ALL,PKGS,Arrays.asList("Settings"),null,null).size()==6,"short labels fall back to package");
        List<String> nullLabel=new ArrayList<>(LABELS);nullLabel.set(3,null);
        check(AppFilter.select(AppFilter.ALL,PKGS,nullLabel,"notes",null).equals(Arrays.asList(3)),"null label uses package");
        check(!AppFilter.inChip(AppFilter.PINNED,null,PINNED),"null package not pinned");

        // chip labels
        check(AppFilter.chipLabel(AppFilter.ALL,12).equals("All (12)"),"chip all");
        check(AppFilter.chipLabel(AppFilter.PINNED,3).equals("Pinned (3)"),"chip pinned");
        check(AppFilter.chipLabel(AppFilter.FLEET,5).equals("Fleet (5)"),"chip fleet");
        check(AppFilter.chipLabel(AppFilter.FLEET,-2).equals("Fleet (0)"),"negative count clamped");

        // count line keeps the previous All wording
        check(AppFilter.countLine(AppFilter.ALL,6,6,6,"").equals("6 apps"),"all line");
        check(AppFilter.countLine(AppFilter.ALL,1,1,1,null).equals("1 app"),"all singular");
        check(AppFilter.countLine(AppFilter.ALL,3,6,6," vic ").equals("3 of 6 apps match \"vic\""),"all search line");
        check(AppFilter.countLine(AppFilter.FLEET,4,4,6,"").equals("4 Fleet apps"),"fleet line");
        check(AppFilter.countLine(AppFilter.PINNED,1,1,6,"").equals("1 Pinned app"),"pinned singular line");
        check(AppFilter.countLine(AppFilter.PINNED,0,0,6,"").equals("0 Pinned apps"),"pinned zero line");
        check(AppFilter.countLine(AppFilter.FLEET,1,4,6,"gps").equals("1 of 4 Fleet apps match \"gps\""),"fleet search line");
        check(AppFilter.countLine(AppFilter.PINNED,1,2,6,"SMS").equals("1 of 2 Pinned apps match \"SMS\""),"pinned search line");

        // empty states
        check(AppFilter.emptyMessage(AppFilter.PINNED,0,"").equals("No pinned apps yet — long-press any app to pin"),"pinned empty");
        check(AppFilter.emptyMessage(AppFilter.PINNED,0,"abc").equals("No pinned apps yet — long-press any app to pin"),"pinned empty even searching");
        check(AppFilter.emptyMessage(AppFilter.PINNED,2,"abc").equals("No pinned apps match \"abc\""),"pinned search empty");
        check(AppFilter.emptyMessage(AppFilter.FLEET,0,null).startsWith("No Fleet apps installed yet"),"fleet empty");
        check(AppFilter.emptyMessage(AppFilter.FLEET,3,"zzz").equals("No Fleet apps match \"zzz\""),"fleet search empty");
        check(AppFilter.emptyMessage(AppFilter.ALL,6,"zzz").equals("No apps match \"zzz\""),"all search empty");
        check(AppFilter.emptyMessage(AppFilter.ALL,0,"").equals("No apps found"),"all empty");
        check(AppFilter.emptyMessage(77,0,"").equals("No apps found"),"unknown chip empty");

        System.out.println("AppFilterTest: "+passed+" checks passed");
    }
}
