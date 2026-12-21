package dev.victorious.dreamos.home;

import static dev.victorious.dreamos.home.FleetPolicy.State;

public final class FleetPolicyTest {
    private static int passed;
    private static void expect(State expected, String pin, long included, boolean present,
                               String installedSigner, long installedCode) {
        State actual=FleetPolicy.compare(pin,included,present,installedSigner,installedCode);
        if(actual!=expected||actual.export!=(expected==State.UPDATE||expected==State.INCLUDED))
            throw new AssertionError("Expected "+expected+" but got "+actual);
        passed++;
    }
    private static void pill(State s,String expected){
        if(!expected.equals(FleetPolicy.pill(s)))throw new AssertionError("pill "+s+": "+FleetPolicy.pill(s));
        passed++;
    }
    public static void main(String[] args) {
        String a="a".repeat(64),b="b".repeat(64);
        expect(State.INCLUDED,a,12,false,null,0);
        expect(State.SAME,a,12,true,a,12);
        expect(State.UPDATE,a,12,true,a,11);
        expect(State.AHEAD,a,12,true,a,2147483648L);
        expect(State.DIFFERENT,a,12,true,b,11);
        expect(State.DIFFERENT,a,12,true,b,12);
        expect(State.UNKNOWN,a,12,true,null,11);
        expect(State.UNKNOWN,a,12,true,a,0);
        expect(State.UNKNOWN,"bad",12,false,null,0);
        expect(State.UNKNOWN,a,0,false,null,0);
        expect(State.LINK,null,0,false,null,0);
        expect(State.EXTERNAL,null,0,true,b,17);
        pill(State.INCLUDED,"MISSING"); pill(State.UPDATE,"UPDATE"); pill(State.SAME,"INSTALLED");
        pill(State.AHEAD,"INSTALLED"); pill(State.EXTERNAL,"INSTALLED"); pill(State.DIFFERENT,"OTHER SIGNER");
        pill(State.LINK,"OPTIONAL"); pill(State.UNKNOWN,"UNKNOWN"); pill(null,"UNKNOWN");
        String sum=FleetPolicy.summary(new State[]{State.SAME,State.AHEAD,State.UPDATE,State.INCLUDED,State.INCLUDED,State.LINK});
        if(!"2 installed · 1 update · 2 missing · 1 other".equals(sum))throw new AssertionError("summary: "+sum);
        passed++;
        String sum2=FleetPolicy.summary(new State[]{State.UPDATE,State.UPDATE});
        if(!"0 installed · 2 updates · 0 missing".equals(sum2))throw new AssertionError("summary2: "+sum2);
        passed++;
        if(!"0 installed · 0 updates · 0 missing".equals(FleetPolicy.summary(null)))throw new AssertionError("null summary");
        passed++;
        if(!"ok".equals(FleetPolicy.pillKind(State.SAME))||!"update".equals(FleetPolicy.pillKind(State.UPDATE))
            ||!"missing".equals(FleetPolicy.pillKind(State.INCLUDED))||!"warn".equals(FleetPolicy.pillKind(State.DIFFERENT)))
            throw new AssertionError("pill kinds");
        passed++;
        System.out.println("Passed "+passed+" fleet update and status pill checks");
    }
}
