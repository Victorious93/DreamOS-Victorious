package dev.victorious.dreamos.home;

final class FleetPolicy {
    enum State {
        INCLUDED("Included", true), UPDATE("Update available", true),
        SAME("Same version", false), AHEAD("Newer installed", false),
        DIFFERENT("Different signer", false), UNKNOWN("Unable to verify", false),
        LINK("Optional release", false), EXTERNAL("Installed externally", false);
        final String label;
        final boolean export;
        State(String label,boolean export){this.label=label;this.export=export;}
    }
    /** Short status pill shown in Fleet Manager. */
    static String pill(State s){
        if(s==null)return "UNKNOWN";
        switch(s){
            case INCLUDED:return "MISSING";
            case UPDATE:return "UPDATE";
            case SAME:case AHEAD:case EXTERNAL:return "INSTALLED";
            case DIFFERENT:return "OTHER SIGNER";
            case LINK:return "OPTIONAL";
            default:return "UNKNOWN";
        }
    }
    /** Pill color kind: ok, update, missing, warn or dim. */
    static String pillKind(State s){
        String t=pill(s);
        switch(t){
            case "INSTALLED":return "ok";
            case "UPDATE":return "update";
            case "MISSING":return "missing";
            case "OPTIONAL":return "dim";
            default:return "warn";
        }
    }
    /** One-line summary of the pills, e.g. "5 installed · 1 update · 2 missing". */
    static String summary(State[] states){
        int installed=0,update=0,missing=0,other=0;
        if(states!=null)for(State s:states){
            String t=pill(s);
            if("INSTALLED".equals(t))installed++;
            else if("UPDATE".equals(t))update++;
            else if("MISSING".equals(t))missing++;
            else other++;
        }
        String out=installed+" installed · "+update+(update==1?" update":" updates")+" · "+missing+" missing";
        if(other>0)out+=" · "+other+" other";
        return out;
    }
    static State compare(String expected,long included,boolean present,String current,long installed){
        if(expected==null)return present?State.EXTERNAL:State.LINK;
        if(!expected.matches("[0-9a-f]{64}")||included<=0)return State.UNKNOWN;
        if(!present)return State.INCLUDED;
        if(current==null||installed<=0)return State.UNKNOWN;
        if(!expected.equals(current))return State.DIFFERENT;
        return installed<included?State.UPDATE:installed>included?State.AHEAD:State.SAME;
    }
}
