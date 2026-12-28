package dev.victorious.dreamos.host;

import java.io.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;
import java.util.function.BooleanSupplier;

/** Download only the fixed GitHub release, using the same bounded verifier as local imports. */
final class RomDownload {
    static URL redirect(URL base,String location)throws IOException{
        if(location==null)throw new IOException("Missing redirect");
        URL next=new URL(base,location);
        String host=next.getHost();
        if(!"https".equals(next.getProtocol())||next.getUserInfo()!=null||
           (next.getPort()!=-1&&next.getPort()!=443)||
           !("github.com".equals(host)||"release-assets.githubusercontent.com".equals(host)
             ||"objects.githubusercontent.com".equals(host)))throw new IOException("Unexpected redirect");
        return next;
    }
    static RomCheck.State fetch(OutputStream out,BooleanSupplier cancelled,RomCheck.Progress progress)throws IOException{
        URL url=new URL(Dashboard.ROM);
        for(int i=0;i<5;i++){
            if(cancelled.getAsBoolean())throw new InterruptedIOException();
            HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
            try{
                c.setInstanceFollowRedirects(false);
                c.setUseCaches(false);
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                c.setRequestProperty("Accept-Encoding","identity");
                int code=c.getResponseCode();
                if(code==301||code==302||code==303||code==307||code==308){
                    url=redirect(url,c.getHeaderField("Location"));
                    continue;
                }
                if(code!=200)throw new IOException("Download unavailable");
                long size=c.getContentLengthLong();
                if(size>=0&&size!=RomCheck.SIZE)return size<RomCheck.SIZE?RomCheck.State.SHORT:RomCheck.State.LARGE;
                try(InputStream in=c.getInputStream()){
                    return RomCheck.verify(in,new FilterOutputStream(out){
                        @Override public void write(byte[] b,int off,int len)throws IOException{
                            if(cancelled.getAsBoolean())throw new InterruptedIOException();
                            out.write(b,off,len);
                        }
                    },progress);
                }
            }finally{c.disconnect();}
        }
        throw new IOException("Too many redirects");
    }
}
