import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

public class Remap {
    static Map<String, String> classMap = new HashMap<String, String>();
    static Map<String, String> fieldMap = new HashMap<String, String>();
    static Map<String, String> methodMap = new HashMap<String, String>();
    static Map<String, String[]> hierarchy = new HashMap<String, String[]>();

    static int warnCount = 0;
    static int printCount = 0;

    static void warn(String msg) {
        warnCount++;
        if (printCount < 80) {
            printCount++;
            System.err.println("[unmapped] " + msg);
        }
    }

    static void parseSrg(String path) throws IOException {
        List<String> lines = new ArrayList<String>();
        FileInputStream in = new FileInputStream(path);
        java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(in, "UTF-8"));
        String line;
        while ((line = br.readLine()) != null) {
            if (line.startsWith("CL: ")) {
                String[] p = line.substring(4).split(" ");
                if (p.length == 2) classMap.put(p[0], p[1]);
            } else if (line.startsWith("FD: ")) {
                String[] p = line.substring(4).split(" ");
                if (p.length == 2) fieldMap.put(p[0], p[1].substring(p[1].lastIndexOf('/') + 1));
            } else if (line.startsWith("MD: ")) {
                String[] p = line.substring(4).split(" ");
                if (p.length == 4) methodMap.put(p[0] + p[1], p[2].substring(p[2].lastIndexOf('/') + 1));
            }
        }
        br.close();
    }

    static void indexHierarchy(File jar) throws IOException {
        ZipFile zf = new ZipFile(jar);
        Enumeration<? extends ZipEntry> en = zf.entries();
        while (en.hasMoreElements()) {
            ZipEntry e = en.nextElement();
            if (!e.getName().endsWith(".class")) continue;
            InputStream in = zf.getInputStream(e);
            ClassReader cr = new ClassReader(in);
            in.close();
            String[] itfs = cr.getInterfaces();
            String[] info = new String[itfs.length + 1];
            info[0] = cr.getSuperName();
            System.arraycopy(itfs, 0, info, 1, itfs.length);
            hierarchy.put(cr.getClassName(), info);
        }
        zf.close();
    }

    static String lookup(String owner, String keyBase, Map<String, String> map) {
        String k = owner + "/" + keyBase;
        String r = map.get(k);
        if (r != null) return r;
        Set<String> visited = new HashSet<String>();
        Deque<String> queue = new ArrayDeque<String>();
        queue.add(owner);
        while (!queue.isEmpty()) {
            String cur = queue.poll();
            if (!visited.add(cur)) continue;
            String[] infos = hierarchy.get(cur);
            if (infos == null) continue;
            for (String p : infos) {
                if (p == null) continue;
                String kk = p + "/" + keyBase;
                String rr = map.get(kk);
                if (rr != null) return rr;
                if (!visited.contains(p)) queue.add(p);
            }
        }
        return null;
    }

    static class SrgRemapper extends Remapper {
        public String map(String internalName) {
            String r = classMap.get(internalName);
            if (r != null) return r;
            if (internalName.startsWith("net/minecraft/")) warn("class " + internalName);
            return internalName;
        }

        public String mapFieldName(String owner, String name, String descriptor) {
            String r = lookup(owner, name, fieldMap);
            if (r != null) return r;
            if (owner.startsWith("net/minecraft/")) warn("field " + owner + "." + name + " " + descriptor);
            return name;
        }

        public String mapMethodName(String owner, String name, String descriptor) {
            if (name.startsWith("<")) return name;
            String r = lookup(owner, name + descriptor, methodMap);
            if (r != null) return r;
            if (owner.startsWith("net/minecraft/")) warn("method " + owner + "." + name + descriptor);
            return name;
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            System.err.println("usage: Remap <in.jar> <out.jar> <mapping.srg> [hierarchy.jar ...]");
            System.exit(1);
        }
        File inFile = new File(args[0]);
        File outFile = new File(args[1]);
        parseSrg(args[2]);
        indexHierarchy(inFile);
        for (int i = 3; i < args.length; i++) indexHierarchy(new File(args[i]));
        System.out.println("srg: " + classMap.size() + " classes, " + fieldMap.size() + " fields, " + methodMap.size() + " methods; hierarchy: " + hierarchy.size() + " classes");

        SrgRemapper remapper = new SrgRemapper();
        ZipFile zf = new ZipFile(inFile);
        ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(outFile));
        int classCount = 0;
        int resCount = 0;
        Enumeration<? extends ZipEntry> en = zf.entries();
        while (en.hasMoreElements()) {
            ZipEntry e = en.nextElement();
            if (e.isDirectory()) continue;
            InputStream in = zf.getInputStream(e);
            if (e.getName().endsWith(".class")) {
                ClassReader cr = new ClassReader(in);
                in.close();
                ClassWriter cw = new ClassWriter(0);
                ClassRemapper crr = new ClassRemapper(cw, remapper);
                cr.accept(crr, 0);
                String newName = remapper.map(cr.getClassName()) + ".class";
                zos.putNextEntry(new ZipEntry(newName));
                zos.write(cw.toByteArray());
                zos.closeEntry();
                classCount++;
            } else {
                zos.putNextEntry(new ZipEntry(e.getName()));
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) zos.write(buf, 0, n);
                zos.closeEntry();
                in.close();
                resCount++;
            }
        }
        zf.close();
        zos.close();
        System.out.println("remapped " + classCount + " classes, copied " + resCount + " resources; unmapped refs: " + warnCount);
    }
}
