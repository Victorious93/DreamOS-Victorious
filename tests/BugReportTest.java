package dev.victorious.tools;

/** Host-JVM checks for the Bug Test report formatter (shared/BugReport.java). */
public final class BugReportTest {
    static int checks;
    static void check(boolean ok,String name){
        checks++;
        if(!ok)throw new AssertionError(name);
    }
    public static void main(String[] args){
        BugReport r=new BugReport("DreamOS Bug Test");
        r.section("ANDROID").add("OK","Android version","15 (API 35)")
         .add("warn","Memory","low").add(" fail ","Fleet","signer")
         .add("INFO","ABI","arm64-v8a");
        check(r.checks()==4,"counts checks, not sections");
        check(r.count(BugReport.OK)==1,"ok count");
        check(r.count(BugReport.WARN)==1,"status is case-insensitive and trimmed");
        check(r.count(BugReport.FAIL)==1,"fail count");
        check(r.summary().equals("1 OK · 1 warnings · 1 failures · 1 info"),"summary: "+r.summary());
        String text=r.text();
        check(text.startsWith("DreamOS Bug Test\n1 OK · 1 warnings · 1 failures · 1 info\n"),"header");
        check(text.contains("\nANDROID\n"),"section header");
        check(text.contains("[WARN] Memory: low\n"),"warn row");
        check(text.contains("[FAIL] Fleet: signer\n"),"fail row");

        BugReport n=new BugReport(null);
        n.add(null,null,null).add("weird","  ","\n");
        check(n.count(BugReport.INFO)==2,"null and unknown status become INFO");
        check(n.text().startsWith("unknown\n"),"null title becomes unknown");
        check(n.text().contains("[INFO] unknown: unknown\n"),"null fields become unknown");

        BugReport m=new BugReport("t");
        m.add("OK","line","a\nb\rc\td");
        check(m.text().contains("[OK] line: a b c d\n"),"newlines and tabs are flattened");
        check(m.rows().size()==1,"rows copy");
        m.rows().clear();
        check(m.checks()==1,"rows() returns a copy");

        BugReport e=new BugReport("empty");
        check(e.checks()==0&&e.summary().equals("0 OK · 0 warnings · 0 failures · 0 info"),"empty report");
        System.out.println("BugReportTest: "+checks+" checks passed");
    }
}
