package dev.victorious.dreamos.home;

import java.util.Arrays;
import java.util.List;

/** Pure-JVM unit tests for pinned apps on DreamOS Home. */
public final class PinStoreTest {
    private static int passed;
    private static void check(boolean cond,String msg){
        if(!cond)throw new AssertionError(msg);
        passed++;
    }

    public static void main(String[] args){
        PinStore s=new PinStore();
        check(s.isEmpty(),"new store empty");
        check(s.pin("a.one"),"pin a");
        check(s.pin("b.two"),"pin b");
        check(!s.pin("a.one"),"duplicate rejected");
        check(!s.pin(null),"null rejected");
        check(!s.pin(""),"empty rejected");
        check(!s.pin("   "),"blank rejected");
        check(!s.pin("bad name"),"space rejected");
        check(!s.pin("bad\nname"),"newline rejected");
        check(s.pin("  c.three "),"trimmed pin");
        check(s.list().equals(Arrays.asList("a.one","b.two","c.three")),"order kept: "+s.list());
        check(s.isPinned("b.two")&&!s.isPinned("zzz")&&!s.isPinned(null),"isPinned");

        check(s.pinTop("d.four"),"pin to top");
        check(s.list().get(0).equals("d.four"),"pinTop at index 0");
        check(!s.pinTop("a.one"),"pinTop duplicate rejected");
        check(s.list().equals(Arrays.asList("d.four","a.one","b.two","c.three")),"pinTop keeps others");

        check(s.moveDown("d.four"),"move down");
        check(s.list().equals(Arrays.asList("a.one","d.four","b.two","c.three")),"after move down");
        check(s.moveUp("d.four"),"move up");
        check(!s.moveUp("d.four"),"move up at top rejected");
        check(!s.moveDown("c.three"),"move down at bottom rejected");
        check(!s.moveUp("missing"),"move missing rejected");
        check(!s.move("a.one",2),"bad delta rejected");
        check(!s.move(null,-1),"null move rejected");
        check(s.moveToTop("c.three"),"move to top");
        check(!s.moveToTop("c.three"),"already top");
        check(s.list().equals(Arrays.asList("c.three","d.four","a.one","b.two")),"after move to top: "+s.list());

        check(s.unpin("d.four"),"unpin");
        check(!s.unpin("d.four"),"unpin twice");
        check(!s.unpin(null),"unpin null");
        check(s.size()==3,"size after unpin");

        String enc=s.encode();
        PinStore back=PinStore.decode(enc);
        check(back.list().equals(s.list()),"encode/decode round trip");
        check(PinStore.decode(null).isEmpty(),"decode null");
        check(PinStore.decode("").isEmpty(),"decode empty");
        PinStore messy=PinStore.decode("x.one\n\nx.one\r\n y.two \n\nbad\u007f");
        check(messy.list().equals(Arrays.asList("x.one","y.two")),"decode dedupes and trims: "+messy.list());

        PinStore big=new PinStore();
        for(int i=0;i<PinStore.MAX_PINS;i++)check(big.pin("p."+i),"fill "+i);
        check(!big.pin("overflow"),"max pins enforced");
        check(!big.pinTop("overflow2"),"max pins enforced for pinTop");

        PinStore o=PinStore.decode("c\na\nzz.missing");
        List<String> pkgs=Arrays.asList("a","b","c","d");
        check(o.order(pkgs).equals(Arrays.asList(2,0,1,3)),"pinned first in pin order: "+o.order(pkgs));
        check(o.pinnedPresent(pkgs)==2,"pinned present skips missing");
        check(o.pinnedPresent(null)==0,"pinned present null");
        check(o.order(null).isEmpty(),"order null");
        check(new PinStore().order(pkgs).equals(Arrays.asList(0,1,2,3)),"no pins keeps order");
        check(o.prune(pkgs)==1&&!o.isPinned("zz.missing"),"prune uninstalled");
        check(o.prune(null)==0,"prune null safe");
        o.clear();
        check(o.isEmpty(),"clear");
        System.out.println("PinStoreTest: passed "+passed+" checks");
    }
}
