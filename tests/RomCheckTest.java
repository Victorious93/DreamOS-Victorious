package dev.victorious.dreamos.host;

import java.io.*;
import java.nio.file.*;
import java.util.zip.*;

public final class RomCheckTest {
    static void check(boolean condition){if(!condition)throw new AssertionError();}
    static void test(InputStream stream,File dest,RomCheck.State want) throws IOException{
        try(InputStream in=stream){
            int[] last={-1};
            RomCheck.State got=RomCheck.inspect(in,dest,p->{check(p>last[0] && p<=100);last[0]=p;});
            if(got!=want)throw new AssertionError(got+" != "+want);
            if(want==RomCheck.State.VERIFIED || want==RomCheck.State.WRAPPED)check(last[0]==100);
            System.out.println("Passed "+want);
        }
    }
    public static void main(String[] args)throws Exception{
        File tmp=File.createTempFile("rom-test",".tmp");
        File wrap=File.createTempFile("rom-wrapper",".zip");
        byte[] header={55,122,(byte)188,(byte)175,39,28};
        try{
            test(new ByteArrayInputStream(header),tmp,RomCheck.State.SHORT);
            test(new ByteArrayInputStream("<html>".getBytes()),tmp,RomCheck.State.OTHER);
            try(ZipOutputStream zip=new ZipOutputStream(new FileOutputStream(wrap))){
                zip.putNextEntry(new ZipEntry("module.prop"));
            }
            test(new FileInputStream(wrap),tmp,RomCheck.State.ZIP);
            check(RomCheck.verifySaved(new ByteArrayInputStream(header),p->{})==RomCheck.State.SHORT);
            try(InputStream zip=new FileInputStream(wrap)){
                check(RomCheck.verifySaved(zip,p->{})==RomCheck.State.OTHER);
            }
            try{
                RomCheck.verifySaved(new ByteArrayInputStream(header),p->{throw new InterruptedIOException();});
                throw new AssertionError("Cancellation ignored");
            }catch(InterruptedIOException expected){ /* user cancelled */ }
            if(args.length==0)return;
            File image=new File(args[0]);
            try(InputStream saved=new FileInputStream(image)){
                check(RomCheck.verifySaved(saved,p->{})==RomCheck.State.VERIFIED);
                System.out.println("Passed saved image readback");
            }
            test(new FileInputStream(image),tmp,RomCheck.State.VERIFIED);
            test(new SequenceInputStream(new FileInputStream(image),new ByteArrayInputStream(header)),tmp,RomCheck.State.LARGE);
            test(new FilterInputStream(new FileInputStream(image)){
                boolean first=true;
                @Override public int read(byte[] b,int off,int len)throws IOException{
                    int n=super.read(b,off,len);
                    if(first && n>10){b[off+10]^=1;first=false;}
                    return n;
                }
            },tmp,RomCheck.State.WRONG_HASH);
            try(ZipOutputStream zip=new ZipOutputStream(new FileOutputStream(wrap))){
                zip.setLevel(0);
                zip.putNextEntry(new ZipEntry("folder/"));
                zip.closeEntry();
                zip.putNextEntry(new ZipEntry("folder/guest.7z"));
                Files.copy(image.toPath(),zip);
            }
            test(new FileInputStream(wrap),tmp,RomCheck.State.WRAPPED);
            test(new FileInputStream(tmp),wrap,RomCheck.State.VERIFIED);
        }finally{tmp.delete();wrap.delete();}
    }
}
