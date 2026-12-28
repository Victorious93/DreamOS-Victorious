package dev.victorious.dreamos.host;

import java.io.*;
import java.net.URL;
import java.nio.file.*;

public final class RomDownloadTest {
    static void require(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        URL base=new URL(Dashboard.ROM);
        require(RomDownload.redirect(base,"/release").getHost().equals("github.com"));
        require(RomDownload.redirect(base,"https://release-assets.githubusercontent.com/a").getPath().equals("/a"));
        for(String location:new String[]{null,"http://github.com/a","https://github.com:8443/",
                "//github.com.example.net/","https://other@github.com/","file:///tmp/a"}){
            try{RomDownload.redirect(base,location);throw new AssertionError(location);}
            catch(IOException expected){}
        }
        try{
            RomDownload.fetch(new ByteArrayOutputStream(),()->true,p->{});
            throw new AssertionError("cancel ignored");
        }catch(InterruptedIOException expected){}
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        require(RomCheck.verify(new ByteArrayInputStream("<html>".getBytes()),out,p->{})==RomCheck.State.OTHER);
        require(out.size()==0);
        System.out.println("Download URL, cancellation and invalid response checks passed");
        if(args.length==0)return;
        Path target=Paths.get(args[0]);
        try(OutputStream file=Files.newOutputStream(target,StandardOpenOption.CREATE_NEW)){
            require(RomDownload.fetch(file,()->false,p->{if(p%20==0)System.out.println(p+"%");})==RomCheck.State.VERIFIED);
        }
        try(InputStream saved=Files.newInputStream(target)){
            require(RomCheck.verifySaved(saved,p->{})==RomCheck.State.VERIFIED);
        }
        System.out.println("Download and readback verified");
    }
}
