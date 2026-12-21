package dev.victorious.dreamos.home;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Arrays;

/** Portable, unprivileged launcher layout. Digest detects accidental corruption only. */
final class PinBackup {
    static final int LIMIT=16384;
    private static final String HEADER="DreamOS pins 1\n";

    private static byte[] digest(byte[] data){
        try{return MessageDigest.getInstance("SHA-256").digest(data);}
        catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    static byte[] pack(PinStore pins) throws IOException {
        if(pins.isEmpty())throw new IOException();
        for(String id:pins.list())
            if(!id.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)*"))throw new IOException();
        byte[] body=(HEADER+pins.encode()).getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        out.write(digest(body));
        out.write(body);
        return out.toByteArray();
    }
    static PinStore read(InputStream in) throws IOException {
        if(in==null)throw new IOException();
        byte[] data=in.readNBytes(LIMIT+1);
        if(data.length<=32||data.length>LIMIT)throw new IOException();
        byte[] body=Arrays.copyOfRange(data,32,data.length);
        if(!MessageDigest.isEqual(digest(body),Arrays.copyOf(data,32)))throw new IOException();
        String text=new String(body,StandardCharsets.UTF_8);
        if(!text.startsWith(HEADER))throw new IOException();
        PinStore pins=PinStore.decode(text.substring(HEADER.length()));
        // Reject noncanonical UTF-8, truncation at MAX_PINS, duplicates and extra fields.
        if(!Arrays.equals(data,pack(pins)))throw new IOException();
        return pins;
    }
}
