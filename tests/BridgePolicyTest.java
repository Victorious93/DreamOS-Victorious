package dev.victorious.dreamos.home;

import dev.victorious.dreamos.home.FleetPolicy.State;

public class BridgePolicyTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        for(int uid:new int[]{0,2000,1000,10001,-1,102000}){
            check(BridgePolicy.accepts(uid,"sendBinder")==(uid==0||uid==2000));
            check(!BridgePolicy.accepts(uid,null));
            check(!BridgePolicy.accepts(uid,"getBinder"));
        }
        for(State state:State.values()){
            boolean verified=state==State.SAME||state==State.AHEAD||state==State.UPDATE;
            check(BridgePolicy.status(state,false,true).startsWith("Bridge connected")==verified);
            check(!BridgePolicy.status(state,true,true).startsWith("Bridge connected"));
            check(!BridgePolicy.status(state,false,false).startsWith("Bridge connected"));
        }
        System.out.println("Bridge sender and status tests passed");
    }
}
