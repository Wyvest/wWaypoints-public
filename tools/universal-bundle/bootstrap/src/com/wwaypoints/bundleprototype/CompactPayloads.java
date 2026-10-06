package com.wwaypoints.bundleprototype;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/** Restores unchanged class/resource bytes; no rewriting of mod behavior. */
public final class CompactPayloads {
    private record Node(String parent) { }
    private record Item(String path,String hash) { }
    private final Map<String,Node> nodes=new HashMap<>();
    private final Map<String,List<Item>> targets=new HashMap<>();
    private final Map<String,byte[]> decoded=new HashMap<>();
    private CompactPayloads() throws Exception {
        try(var input=new DataInputStream(new InflaterInputStream(resource("META-INF/wwaypoints-compact/index.bin.z")))) {
            if(input.readInt()!=0x57574331)throw new IOException("Invalid compact index");
            int count=input.readInt();if(count<0||count>20000)throw new IOException("Invalid node count");
            for(int i=0;i<count;i++)nodes.put(input.readUTF(),new Node(input.readUTF()));
            count=input.readInt();if(count<1||count>100)throw new IOException("Invalid payload count");
            for(int i=0;i<count;i++) {
                String target=input.readUTF();int size=input.readInt();
                if(size<1||size>10000)throw new IOException("Invalid file count");
                var files=new ArrayList<Item>();
                for(int j=0;j<size;j++)files.add(new Item(input.readUTF(),input.readUTF()));
                targets.put(target,files);
            }
        }
        try(var zip=new ZipInputStream(resource("META-INF/wwaypoints-compact/base.bin"))) {
            for(ZipEntry entry;(entry=zip.getNextEntry())!=null;)if(!entry.isDirectory()) {
                byte[] data=zip.readAllBytes();decoded.put(digest(data),data);
            }
        }
    }
    public static Path restore(String target,String expected) throws Exception {
        Path directory=Paths.get(System.getProperty("java.io.tmpdir"),"wwaypoints-compact-prototype",expected);
        Files.createDirectories(directory);
        Path destination=directory.resolve(Paths.get(target).getFileName().toString());
        if(Files.isRegularFile(destination)&&expected.equals(digest(Files.readAllBytes(destination)))) {
            System.setProperty("wwaypoints.compact.cacheHit","true");return destination;
        }
        long started=System.nanoTime();var pack=new CompactPayloads();
        List<Item> selected=pack.targets.get(target);if(selected==null)throw new IOException("Unknown compact payload: "+target);
        var contents=new LinkedHashMap<String,byte[]>();
        for(Item item:selected)contents.put(item.path,pack.decode(item.hash,new HashSet<>()));
        byte[] jar=CanonicalJar.write(contents);
        if(!expected.equals(digest(jar)))throw new IOException("Reconstructed JAR checksum mismatch");
        Path temporary=Files.createTempFile(directory,"reconstruct-",".tmp");
        Files.write(temporary,jar);Files.move(temporary,destination,StandardCopyOption.REPLACE_EXISTING);
        System.setProperty("wwaypoints.compact.cacheHit","false");
        System.setProperty("wwaypoints.compact.reconstructionMillis",Long.toString((System.nanoTime()-started)/1000000));
        System.out.println("[wWaypoints Compact] restored "+contents.size()+" files, "+pack.decoded.size()+" decoded blocks in "+System.getProperty("wwaypoints.compact.reconstructionMillis")+" ms");
        return destination;
    }
    private byte[] decode(String hash,Set<String> visiting) throws Exception {
        byte[] cached=decoded.get(hash);if(cached!=null)return cached;
        if(!visiting.add(hash)||visiting.size()>128)throw new IOException("Invalid compact dependency graph");
        Node node=nodes.get(hash);if(node==null)throw new IOException("Missing compact block: "+hash);
        byte[] dictionary=null;
        if(!node.parent.isEmpty()) {
            byte[] parent=decode(node.parent,visiting);
            dictionary=Arrays.copyOfRange(parent,Math.max(0,parent.length-32768),parent.length);
        }
        byte[] packed;
        try(var input=resource("META-INF/wwaypoints-compact/pieces/"+hash)){packed=input.readAllBytes();}
        Inflater inflater=new Inflater();var output=new ByteArrayOutputStream();
        try {
            inflater.setInput(packed);byte[] buffer=new byte[8192];
            while(!inflater.finished()) {
                int length=inflater.inflate(buffer);
                if(length>0)output.write(buffer,0,length);
                else if(inflater.needsDictionary()&&dictionary!=null)inflater.setDictionary(dictionary);
                else if(!inflater.finished())throw new IOException("Truncated compact block: "+hash);
                if(output.size()>16*1024*1024)throw new IOException("Oversized compact block");
            }
        } finally {inflater.end();}
        byte[] data=output.toByteArray();if(!hash.equals(digest(data)))throw new IOException("Compact block checksum mismatch: "+hash);
        visiting.remove(hash);decoded.put(hash,data);return data;
    }
    static InputStream resource(String name) throws IOException {
        InputStream input=CompactPayloads.class.getResourceAsStream("/"+name);
        if(input==null)throw new FileNotFoundException(name);return input;
    }
    static String digest(byte[] data) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }
}
