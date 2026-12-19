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
        System.out.println("Passed "+passed+" fleet update decisions");
    }
}
