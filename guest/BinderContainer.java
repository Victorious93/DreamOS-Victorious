package moe.shizuku.api;

import android.os.IBinder;
import android.os.Parcel;
import android.os.Parcelable;

/** Wire type expected by ShizukuV. A single strong Binder reference. */
public final class BinderContainer implements Parcelable {
    public final IBinder handle;
    private BinderContainer(Parcel source){handle=source.readStrongBinder();}
    public int describeContents(){return 0;}
    public void writeToParcel(Parcel out,int flags){out.writeStrongBinder(handle);}
    public static final Parcelable.Creator<BinderContainer> CREATOR=new Parcelable.Creator<BinderContainer>(){
        public BinderContainer createFromParcel(Parcel source){return new BinderContainer(source);}
        public BinderContainer[] newArray(int count){return new BinderContainer[count];}
    };
}
