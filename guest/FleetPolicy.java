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
    static State compare(String expected,long included,boolean present,String current,long installed){
        if(expected==null)return present?State.EXTERNAL:State.LINK;
        if(!expected.matches("[0-9a-f]{64}")||included<=0)return State.UNKNOWN;
        if(!present)return State.INCLUDED;
        if(current==null||installed<=0)return State.UNKNOWN;
        if(!expected.equals(current))return State.DIFFERENT;
        return installed<included?State.UPDATE:installed>included?State.AHEAD:State.SAME;
    }
}
