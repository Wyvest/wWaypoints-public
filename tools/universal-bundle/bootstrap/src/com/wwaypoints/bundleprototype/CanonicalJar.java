package com.wwaypoints.bundleprototype;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.CRC32;

/** A deterministic stored ZIP, so independent reconstruction has one exact hash. */
final class CanonicalJar {
    static byte[] write(LinkedHashMap<String,byte[]> files) throws IOException {
        var out=new ByteArrayOutputStream();var directory=new ByteArrayOutputStream();
        for(var file:files.entrySet()) {
            byte[] name=file.getKey().getBytes(StandardCharsets.UTF_8),data=file.getValue();
            CRC32 checksum=new CRC32();checksum.update(data);long crc=checksum.getValue();int offset=out.size();
            number(out,0x04034b50,4);number(out,20,2);number(out,0x800,2);number(out,0,2);
            number(out,0,2);number(out,33,2);number(out,crc,4);number(out,data.length,4);number(out,data.length,4);
            number(out,name.length,2);number(out,0,2);out.write(name);out.write(data);
            number(directory,0x02014b50,4);number(directory,20,2);number(directory,20,2);number(directory,0x800,2);
            number(directory,0,2);number(directory,0,2);number(directory,33,2);number(directory,crc,4);
            number(directory,data.length,4);number(directory,data.length,4);number(directory,name.length,2);
            number(directory,0,2);number(directory,0,2);number(directory,0,2);number(directory,0,2);
            number(directory,0,4);number(directory,offset,4);directory.write(name);
        }
        int offset=out.size();directory.writeTo(out);
        number(out,0x06054b50,4);number(out,0,2);number(out,0,2);number(out,files.size(),2);number(out,files.size(),2);
        number(out,directory.size(),4);number(out,offset,4);number(out,0,2);return out.toByteArray();
    }
    private static void number(OutputStream out,long value,int count) throws IOException {
        for(int i=0;i<count;i++)out.write((int)(value >>> (8*i))&255);
    }
}
