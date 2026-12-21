package dev.victorious.dreamos.home;

/** Pure-JVM unit tests for the DreamOS Home Setup Checklist state. */
public final class SetupChecklistTest {
    private static int passed;
    private static void check(boolean cond,String msg){
        if(!cond)throw new AssertionError(msg);
        passed++;
    }

    public static void main(String[] args){
        boolean[] none=SetupChecklist.evaluate(false,false,0,5,false);
        check(SetupChecklist.ready(none)==0,"nothing ready");
        check("0/4 ready".equals(SetupChecklist.progress(none)),"progress 0");
        check(!SetupChecklist.allReady(none),"not all ready");
        check(SetupChecklist.expanded("auto",none),"auto open while incomplete");

        boolean[] two=SetupChecklist.evaluate(true,false,5,5,false);
        check(SetupChecklist.ready(two)==2,"two ready");
        check("2/4 ready".equals(SetupChecklist.progress(two)),"progress 2");
        check(two[SetupChecklist.HOME]&&!two[SetupChecklist.STORE]&&two[SetupChecklist.FLEET],"step mapping");

        boolean[] partial=SetupChecklist.evaluate(false,false,4,5,false);
        check(!partial[SetupChecklist.FLEET],"4/5 fleet not ready");
        boolean[] over=SetupChecklist.evaluate(false,false,9,5,false);
        check(over[SetupChecklist.FLEET],"installed clamped to total");
        boolean[] zero=SetupChecklist.evaluate(false,false,0,0,false);
        check(!zero[SetupChecklist.FLEET],"zero total never ready");
        boolean[] neg=SetupChecklist.evaluate(false,false,-3,5,false);
        check(!neg[SetupChecklist.FLEET],"negative installed");

        boolean[] all=SetupChecklist.evaluate(true,true,7,7,true);
        check(SetupChecklist.allReady(all),"all ready");
        check("4/4 ready".equals(SetupChecklist.progress(all)),"progress 4");
        check(!SetupChecklist.expanded("auto",all),"auto collapses when all ready");
        check(SetupChecklist.expanded("open",all),"owner can expand when all ready");
        check(!SetupChecklist.expanded("closed",none),"owner can collapse while incomplete");
        check(SetupChecklist.expanded(null,none),"null mode treated as auto");
        check(SetupChecklist.expanded("junk",all)==false,"unknown mode treated as auto");
        check("Expand".equals(SetupChecklist.toggleLabel(false))&&"Collapse".equals(SetupChecklist.toggleLabel(true)),"toggle labels");

        check(SetupChecklist.ready(null)==0,"ready null");
        check(SetupChecklist.ready(new boolean[]{true})==1,"short array");
        check("▱▱▱▱".equals(SetupChecklist.bar(none)),"bar empty: "+SetupChecklist.bar(none));
        check("▰▰▰▰".equals(SetupChecklist.bar(all)),"bar full");
        check("▰▰▱▱".equals(SetupChecklist.bar(two)),"bar two");

        check("3/5 installed".equals(SetupChecklist.fleetDetail(3,5)),"fleet detail");
        check("5/5 installed".equals(SetupChecklist.fleetDetail(8,5)),"fleet detail clamp");
        check("0/5 installed".equals(SetupChecklist.fleetDetail(-1,5)),"fleet detail negative");
        check(SetupChecklist.rowText(0,true,null).startsWith("✓"),"done row mark");
        check(SetupChecklist.rowText(1,false,"x").startsWith("○"),"todo row mark");
        check(SetupChecklist.rowText(2,false,"3/5 installed").contains("3/5 installed"),"row detail");
        check(SetupChecklist.rowText(9,false,null).length()>0,"row out of range safe");
        check(SetupChecklist.rowText(-1,true,null).length()>0,"row negative safe");

        check(SetupChecklist.coreFleet(false).length==5,"standard core fleet");
        check(SetupChecklist.coreFleet(true).length==7,"rooted core fleet");
        for(String id:SetupChecklist.coreFleet(false))check(!id.contains("victorroot")&&!id.equals("com.termux"),"standard core has no rooted-only app");
        check(SetupChecklist.isKeyboard("com.victorious.keyboard")&&SetupChecklist.isKeyboard("com.victorious.keyboard.debug"),"keyboard ids");
        check(!SetupChecklist.isKeyboard(null),"keyboard null");
        check(SetupChecklist.TITLES.length==SetupChecklist.STEPS&&SetupChecklist.ACTIONS.length==SetupChecklist.STEPS,"titles and actions");
        System.out.println("SetupChecklistTest: passed "+passed+" checks");
    }
}
