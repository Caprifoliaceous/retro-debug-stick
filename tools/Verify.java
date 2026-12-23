import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.io.File;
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

public class Verify {
    static class ClassInfo {
        String name;
        String superName;
        String[] interfaces = new String[0];
        Set<String> methods = new HashSet<String>();
        Set<String> fields = new HashSet<String>();
        Set<String> declaredFields = new HashSet<String>();
    }

    static Map<String, ClassInfo> info = new HashMap<String, ClassInfo>();
    static int errors = 0;
    static int checked = 0;

    static void err(String msg) {
        errors++;
        if (errors <= 100) System.out.println("MISSING: " + msg);
    }

    static void indexJar(File jar) throws Exception {
        ZipFile zf = new ZipFile(jar);
        Enumeration<? extends ZipEntry> en = zf.entries();
        while (en.hasMoreElements()) {
            ZipEntry e = en.nextElement();
            if (!e.getName().endsWith(".class")) continue;
            InputStream in = zf.getInputStream(e);
            ClassReader cr = new ClassReader(in);
            in.close();
            final ClassInfo ci = new ClassInfo();
            ci.name = cr.getClassName();
            cr.accept(new ClassVisitor(Opcodes.ASM5) {
                public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                    ci.superName = superName;
                    if (interfaces != null) ci.interfaces = interfaces;
                }
                public FieldVisitor visitField(int access, String name, String desc, String signature, Object value) {
                    ci.fields.add(name);
                    ci.declaredFields.add(name + ":" + desc);
                    return null;
                }
                public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                    ci.methods.add(name + desc);
                    return null;
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            info.put(ci.name, ci);
        }
        zf.close();
    }

    static boolean hasMethod0(ClassInfo ci, String key, Set<String> visited, boolean[] incomplete) {
        if (ci == null) { incomplete[0] = true; return false; }
        if (!visited.add(ci.name)) return false;
        if (ci.methods.contains(key)) return true;
        if (ci.superName != null && hasMethod0(info.get(ci.superName), key, visited, incomplete)) return true;
        for (String itf : ci.interfaces) {
            if (hasMethod0(info.get(itf), key, visited, incomplete)) return true;
        }
        return false;
    }

    static boolean missingMethod(ClassInfo ci, String key) {
        boolean[] incomplete = new boolean[1];
        boolean found = hasMethod0(ci, key, new HashSet<String>(), incomplete);
        return !found && !incomplete[0];
    }

    static boolean hasField(ClassInfo ci, String name, Set<String> visited) {
        if (ci == null || !visited.add(ci.name)) return false;
        if (ci.fields.contains(name)) return true;
        if (ci.superName != null && hasField(info.get(ci.superName), name, visited)) return true;
        for (String itf : ci.interfaces) {
            if (hasField(info.get(itf), name, visited)) return true;
        }
        return false;
    }

    static void checkClassRef(String from, String type) {
        if (type == null) return;
        if (type.startsWith("net/minecraft/") && !type.startsWith("net/minecraft/launchwrapper/")) {
            checked++;
            if (!info.containsKey(type) && !type.equals("net/minecraft/client/main/Main")) {
                err(from + " -> class " + type);
            }
        }
    }

    static void checkDesc(String from, String desc) {
        Type t = Type.getType(desc);
        if (t.getSort() == Type.METHOD) {
            for (Type a : t.getArgumentTypes()) checkType(from, a);
            checkType(from, t.getReturnType());
        } else {
            checkType(from, t);
        }
    }

    static void checkType(String from, Type t) {
        if (t.getSort() == Type.OBJECT) checkClassRef(from, t.getInternalName());
        else if (t.getSort() == Type.ARRAY) checkType(from, t.getElementType());
        else if (t.getSort() == Type.METHOD) checkDesc(from, t.getDescriptor());
    }

    public static void main(String[] args) throws Exception {
        // args: target.jar index1.jar index2.jar ...
        File target = new File(args[0]);
        for (int i = 1; i < args.length; i++) indexJar(new File(args[i]));
        // index target classes as well so pistorder -> pistorder refs resolve
        indexJar(target);

        final ZipFile zf = new ZipFile(target);
        Enumeration<? extends ZipEntry> en = zf.entries();
        while (en.hasMoreElements()) {
            ZipEntry e = en.nextElement();
            if (!e.getName().endsWith(".class")) continue;
            InputStream in = zf.getInputStream(e);
            ClassReader cr = new ClassReader(in);
            in.close();
            final String from = cr.getClassName();
            cr.accept(new ClassVisitor(Opcodes.ASM5) {
                public FieldVisitor visitField(int access, String name, String desc, String signature, Object value) {
                    checkDesc(from, desc);
                    return null;
                }
                public org.objectweb.asm.AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                    checkDesc(from, desc);
                    return new org.objectweb.asm.AnnotationVisitor(Opcodes.ASM5) {
                        public void visit(String name, Object value) {
                            if (value instanceof Type) checkType(from, (Type) value);
                        }
                        public void visitEnum(String name, String desc, String value) {
                            checkDesc(from, desc);
                        }
                        public org.objectweb.asm.AnnotationVisitor visitAnnotation(String name, String desc) {
                            checkDesc(from, desc);
                            return this;
                        }
                    };
                }
                public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                    if (!name.equals("<init>")) {
                        checked++;
                        if (missingMethod(info.get(from), name + desc)) {
                            err(from + " -> own method " + name + desc);
                        }
                    }
                    checkDesc(from, desc);
                    if (exceptions != null) for (String ex : exceptions) checkClassRef(from, ex);
                    return new MethodVisitor(Opcodes.ASM5) {
                        public void visitTypeInsn(int opcode, String type) {
                            checkClassRef(from, type);
                        }
                        public void visitFieldInsn(int opcode, String owner, String name, String desc) {
                            checkDesc(from, desc);
                            ClassInfo ci = info.get(owner);
                            if (ci == null) return;
                            checked++;
                            if (!hasField(ci, name, new HashSet<String>())) {
                                err(from + " -> field " + owner + "." + name + " " + desc);
                            }
                        }
                        public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                            checkDesc(from, desc);
                            ClassInfo ci = info.get(owner);
                            if (ci == null) return;
                            if (name.equals("<init>")) {
                                checked++;
                                if (!ci.methods.contains(name + desc)) err(from + " -> ctor " + owner + ".<init>" + desc);
                                return;
                            }
                            checked++;
                            if (missingMethod(ci, name + desc)) {
                                err(from + " -> method " + owner + "." + name + desc);
                            }
                        }
                        public void visitInvokeDynamicInsn(String name, String desc, Handle bsm, Object... bsmArgs) {
                            checkDesc(from, desc);
                            checkDesc(from, bsm.getDesc());
                            for (Object a : bsmArgs) {
                                if (a instanceof Type) checkType(from, (Type) a);
                                if (a instanceof Handle) {
                                    Handle h = (Handle) a;
                                    checked++;
                                    ClassInfo ci = info.get(h.getOwner());
                                    if (ci != null && missingMethod(ci, h.getName() + h.getDesc())) {
                                        err(from + " -> indy handle " + h.getOwner() + "." + h.getName() + h.getDesc());
                                    }
                                }
                            }
                        }
                        public void visitLdcInsn(Object value) {
                            if (value instanceof Type) checkType(from, (Type) value);
                        }
                        public void visitMultiANewArrayInsn(String desc, int dims) {
                            checkDesc(from, desc);
                        }
                        public void visitTryCatchBlock(org.objectweb.asm.Label start, org.objectweb.asm.Label end, org.objectweb.asm.Label handler, String type) {
                            checkClassRef(from, type);
                        }
                        public void visitLocalVariable(String name, String desc, String signature, org.objectweb.asm.Label start, org.objectweb.asm.Label end, int index) {
                            checkDesc(from, desc);
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        zf.close();
        System.out.println("checked " + checked + " references, missing: " + errors);
        if (errors > 0) System.exit(1);
    }
}
