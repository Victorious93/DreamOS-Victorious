package dev.victorious.dreamos.home;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import java.util.concurrent.atomic.AtomicReference;
import moe.shizuku.api.BinderContainer;

/** Receive service presence only. No client attachment, permission request or command interface. */
public final class BridgeProvider extends ContentProvider {
    private static final AtomicReference<IBinder> current=new AtomicReference<>();
    private static final String EXTRA="com.victorious.shizukuv.intent.extra.BINDER";
    static boolean connected(){
        IBinder service=current.get();
        return service!=null&&service.isBinderAlive();
    }
    @Override public boolean onCreate(){return true;}
    @Override public Bundle call(String method,String arg,Bundle extras){
        if(!BridgePolicy.accepts(Binder.getCallingUid(),method)||extras==null)return null;
        try{
            extras.setClassLoader(BinderContainer.class.getClassLoader());
            BinderContainer box=extras.getParcelable(EXTRA,BinderContainer.class);
            IBinder next=box==null?null:box.handle;
            if(next==null||!"moe.shizuku.server.IShizukuService".equals(next.getInterfaceDescriptor())
                    ||!next.pingBinder())return null;
            synchronized(current){
                if(current.get()!=next){
                    next.linkToDeath(()->current.compareAndSet(next,null),0);
                    current.set(next);
                }
                if(!next.isBinderAlive()){current.compareAndSet(next,null);return null;}
            }
            return new Bundle();
        }catch(RemoteException | RuntimeException invalid){return null;}
    }
    @Override public Cursor query(Uri u,String[] p,String s,String[] a,String order){return null;}
    @Override public String getType(Uri u){return null;}
    @Override public Uri insert(Uri u,ContentValues v){return null;}
    @Override public int update(Uri u,ContentValues v,String s,String[] a){return 0;}
    @Override public int delete(Uri u,String s,String[] a){return 0;}
}
