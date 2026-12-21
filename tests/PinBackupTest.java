package dev.victorious.dreamos.home;

import java.io.*;
import java.util.Arrays;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

public class PinBackupTest {
    static void reject(byte[] bytes)throws Exception{
        try{PinBackup.read(new ByteArrayInputStream(bytes));throw new AssertionError("accepted invalid layout");}
        catch(IOException expected){}
    }
    static byte[] signed(String text)throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] body=text.getBytes(StandardCharsets.UTF_8);
        out.write(MessageDigest.getInstance("SHA-256").digest(body));
        out.write(body);
        return out.toByteArray();
    }
    public static void main(String[] args)throws Exception{
        PinStore pins=new PinStore();
        for(int i=0;i<48;i++)pins.pin("app."+"a".repeat(248)+i);
        pins.moveToTop(pins.list().get(47));
        byte[] data=PinBackup.pack(pins);
        if(!PinBackup.read(new ByteArrayInputStream(data)).list().equals(pins.list()))throw new AssertionError();
        reject(Arrays.copyOf(data,data.length-1));
        data[32]^=1;
        reject(data);
        reject(new byte[PinBackup.LIMIT+1]);
        reject(signed("DreamOS pins 2\ncom.example"));
        for(String invalid:new String[]{"","../file","app.name\napp.name","a.b\n","app..bad",pins.encode()+"\na.more"})
            reject(signed("DreamOS pins 1\n"+invalid));
        System.out.println("Pin backup round trip and malformed layout checks passed");
    }
}
