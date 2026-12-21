package dev.victorious.dreamos.home;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Ordered list of apps the owner pinned to the top of DreamOS Home.
 * Pure Java (no Android classes) so pin, unpin, reorder, dedupe and null-safety can be
 * unit tested on the host JVM. Home.java stores {@link #encode()} in SharedPreferences.
 */
public final class PinStore {
    /** Upper bound so a corrupted or huge preference can never slow down the launcher. */
    public static final int MAX_PINS=48;
    private static final char SEP='\n';
    private final List<String> pins=new ArrayList<>();

    /** Package names never contain spaces or control characters; reject anything else. */
    static boolean valid(String id){
        if(id==null)return false;
        String s=id.trim();
        if(s.isEmpty()||s.length()>255)return false;
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(Character.isWhitespace(c)||Character.isSpaceChar(c)||Character.isISOControl(c))return false;
        }
        return true;
    }

    /** Reads a stored list. Null, empty, duplicate and malformed entries are dropped. */
    public static PinStore decode(String stored){
        PinStore store=new PinStore();
        if(stored==null)return store;
        for(String part:stored.split("\\s+"))store.pin(part);
        return store;
    }

    /** Stored form: one package per line, in pin order. */
    public String encode(){return String.join(String.valueOf(SEP),pins);}

    /** Adds an app to the end of the pinned list. Returns false for invalid, duplicate or full. */
    public boolean pin(String id){
        if(!valid(id))return false;
        String s=id.trim();
        if(pins.contains(s)||pins.size()>=MAX_PINS)return false;
        pins.add(s);
        return true;
    }

    /** Pins an app at the top of the pinned list ("Pin to Top"). False for invalid, duplicate or full. */
    public boolean pinTop(String id){
        if(!pin(id))return false;
        moveToTop(id.trim());
        return true;
    }

    public boolean unpin(String id){
        if(id==null)return false;
        return pins.remove(id.trim());
    }

    public boolean isPinned(String id){return id!=null&&pins.contains(id.trim());}

    public int size(){return pins.size();}
    public boolean isEmpty(){return pins.isEmpty();}
    public int indexOf(String id){return id==null?-1:pins.indexOf(id.trim());}
    public List<String> list(){return Collections.unmodifiableList(new ArrayList<>(pins));}
    public void clear(){pins.clear();}

    /** Moves a pinned app one place up (delta -1) or down (delta +1). False at the edges. */
    public boolean move(String id,int delta){
        int i=indexOf(id);
        if(i<0||(delta!=-1&&delta!=1))return false;
        int j=i+delta;
        if(j<0||j>=pins.size())return false;
        Collections.swap(pins,i,j);
        return true;
    }
    public boolean moveUp(String id){return move(id,-1);}
    public boolean moveDown(String id){return move(id,1);}

    /** Moves a pinned app to the very top. */
    public boolean moveToTop(String id){
        int i=indexOf(id);
        if(i<=0)return false;
        pins.add(0,pins.remove(i));
        return true;
    }

    /**
     * Splits the visible apps into pinned-first order. {@code packages} is the list of
     * installed launcher packages in their current (alphabetical) order; the result holds
     * indexes into that list: pinned apps first in pin order, then the rest unchanged.
     * Pinned packages that are not installed are skipped, never shown as broken rows.
     */
    public List<Integer> order(List<String> packages){
        List<Integer> out=new ArrayList<>();
        if(packages==null)return out;
        boolean[] used=new boolean[packages.size()];
        for(String p:pins){
            for(int i=0;i<packages.size();i++){
                if(!used[i]&&p.equals(packages.get(i))){out.add(i);used[i]=true;break;}
            }
        }
        for(int i=0;i<packages.size();i++)if(!used[i])out.add(i);
        return out;
    }

    /** Number of pinned apps that are present in {@code packages}. */
    public int pinnedPresent(Collection<String> packages){
        if(packages==null)return 0;
        int n=0;
        for(String p:pins)if(packages.contains(p))n++;
        return n;
    }

    /** Drops pins for apps that are no longer installed. Returns how many were removed. */
    public int prune(Collection<String> installed){
        if(installed==null)return 0;
        int before=pins.size();
        pins.removeIf(p->!installed.contains(p));
        return before-pins.size();
    }
}
