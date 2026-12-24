package dev.victorious.dreamos.home;

final class BridgePolicy {
    static boolean accepts(int uid,String method){
        return (uid==0||uid==2000)&&"sendBinder".equals(method);
    }
    static String status(FleetPolicy.State state,boolean disabled,boolean alive){
        if(state==FleetPolicy.State.INCLUDED)return "Bridge · Install ShizukuV in this guest";
        if(disabled)return "Bridge · Manager disabled or suspended";
        if(state!=FleetPolicy.State.SAME&&state!=FleetPolicy.State.UPDATE&&state!=FleetPolicy.State.AHEAD)
            return "Bridge · Manager identity unverified";
        return alive?"Bridge connected · Access not requested":
            "No bridge connection · Open ShizukuV to check the service";
    }
}
