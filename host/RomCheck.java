package dev.victorious.dreamos.host;

import java.io.*;
import java.security.*;
import java.util.Locale;
import java.util.zip.*;

/** Streaming validator. The only allowed extracted output is the pinned ROM. */
final class RomCheck {
    static final long SIZE=857353983L;
    static final String DIGEST="1707e3e9bcf9a2441405ec66890f8aa8608b7e83bb4233cd6823a04ad070e4dc";
    enum State { VERIFIED, WRAPPED, SHORT, LARGE, WRONG_HASH, OTHER, ZIP, SPACE }
    interface Progress { void update(int percent) throws InterruptedIOException; }
    static State inspect(InputStream source,File temp,Progress progress) throws IOException {
        BufferedInputStream in=new BufferedInputStream(source,65536);
        in.mark(8);
        int first=in.read(),second=in.read();
        in.reset();
        if(first<0 || second<0)return State.SHORT;
        if(first=='P' && second=='K'){
            ZipInputStream zip=new ZipInputStream(in);
            try{
                ZipEntry e=zip.getNextEntry();
                for(int i=0;i<32 && e!=null && e.isDirectory();i++){
                    if(zip.read()!=-1)return State.ZIP;
                    e=zip.getNextEntry();
                }
                if(e==null || e.isDirectory() || !e.getName().toLowerCase(Locale.ROOT).endsWith(".7z"))return State.ZIP;
                if(temp.getParentFile().getUsableSpace()<SIZE+67108864L)return State.SPACE;
                // The caller supplies an app-private temporary file, never an archive pathname.
                State result;
                try(OutputStream out=new BufferedOutputStream(new FileOutputStream(temp))){
                    result=verify(zip,out,progress);
                }
                if(result!=State.VERIFIED)return result;
                return zip.getNextEntry()==null?State.WRAPPED:State.ZIP;
            }finally{zip.close();}
        }
        return verify(in,null,progress);
    }
    // Export destinations must contain the raw image. Never unwrap a second ZIP here.
    static State verifySaved(InputStream saved,Progress progress) throws IOException {
        if(saved==null)throw new IOException("Cannot reopen saved document");
        return verify(saved,null,progress);
    }
    private static State verify(InputStream in,OutputStream out,Progress progress) throws IOException {
        MessageDigest md;
        try{md=MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
        byte[] buffer=new byte[262144];
        byte[] magic={55,122,(byte)188,(byte)175,39,28};
        int last=-1;
        long total=0;
        for(int n;(n=in.read(buffer))!=-1;){
            for(int j=0;j<n && total+j<magic.length;j++)
                if(buffer[j]!=magic[(int)total+j])return State.OTHER;
            total+=n;
            if(total>SIZE)return State.LARGE;
            md.update(buffer,0,n);
            if(out!=null)out.write(buffer,0,n);
            int percent=(int)(total*100/SIZE);
            if(percent!=last){progress.update(percent);last=percent;}
        }
        if(total!=SIZE)return State.SHORT;
        StringBuilder hash=new StringBuilder();
        for(byte b:md.digest())hash.append(String.format(Locale.ROOT,"%02x",b&255));
        return DIGEST.contentEquals(hash)?State.VERIFIED:State.WRONG_HASH;
    }
}
