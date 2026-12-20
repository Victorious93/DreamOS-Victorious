package dev.victorious.tools;

import java.util.ArrayList;
import java.util.List;

/**
 * Plain-text bug report builder for the in-app Bug Test / Self-Check.
 * Pure Java (no Android classes) so it is unit tested on the host JVM.
 * Status labels: OK, WARN, FAIL, INFO.
 */
public final class BugReport {
    public static final String OK="OK", WARN="WARN", FAIL="FAIL", INFO="INFO";
    private final String title;
    private final List<String[]> rows=new ArrayList<>();
    private String section="";

    public BugReport(String title){this.title=clean(title);}

    public BugReport section(String name){section=clean(name);rows.add(new String[]{"#",section,""});return this;}

    /** Adds one check. Unknown status values become INFO; nulls become "unknown". */
    public BugReport add(String status,String name,String value){
        String s=status==null?INFO:status.trim().toUpperCase(java.util.Locale.ROOT);
        if(!OK.equals(s)&&!WARN.equals(s)&&!FAIL.equals(s))s=INFO;
        rows.add(new String[]{s,clean(name),clean(value)});
        return this;
    }

    static String clean(String s){
        if(s==null)return "unknown";
        String t=s.replace('\r',' ').replace('\n',' ').replace('\t',' ').trim();
        return t.isEmpty()?"unknown":t;
    }

    public int count(String status){
        int n=0;
        for(String[] r:rows)if(r[0].equals(status))n++;
        return n;
    }
    public int checks(){int n=0;for(String[] r:rows)if(!r[0].equals("#"))n++;return n;}

    public String summary(){
        return count(OK)+" OK · "+count(WARN)+" warnings · "+count(FAIL)+" failures · "+count(INFO)+" info";
    }

    /** Rows as {status, name, value}; section rows have status "#". */
    public List<String[]> rows(){return new ArrayList<>(rows);}

    public String text(){
        StringBuilder b=new StringBuilder();
        b.append(title).append('\n').append(summary()).append('\n');
        for(String[] r:rows){
            if(r[0].equals("#")){b.append('\n').append(r[1]).append('\n');continue;}
            b.append('[').append(r[0]).append("] ").append(r[1]).append(": ").append(r[2]).append('\n');
        }
        return b.toString();
    }
}
