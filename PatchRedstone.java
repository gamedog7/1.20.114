import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public class PatchRedstone {

    private static final String JAR_PATH = "C:\\chenjingshuo01\\myworldccs\\.minecraft\\versions\\1.20.114红石模板更新\\1.20.114红石模板更新.jar";
    private static final String OUT_DIR = "C:\\chenjingshuo01\\myworldccs\\.minecraft\\1.20.114_source\\out";
    private static final String ASSETS_DIR = "C:\\chenjingshuo01\\myworldccs\\.minecraft\\1.20.114_source\\assets_build";

    public static void main(String[] args) throws Exception {
        Path jar = Paths.get(JAR_PATH);

        Map<String, byte[]> additions = new LinkedHashMap<>();
        try (var stream = Files.walk(Paths.get(OUT_DIR))) {
            stream.filter(Files::isRegularFile).forEach(p -> {
                String name = p.getFileName().toString();
                if (name.endsWith(".class")) {
                    try {
                        additions.put(name, Files.readAllBytes(p));
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                }
            });
        }
        Path assetsRoot = Paths.get(ASSETS_DIR);
        if (Files.exists(assetsRoot)) {
            try (var stream = Files.walk(assetsRoot)) {
                stream.filter(Files::isRegularFile).forEach(p -> {
                    String rel = assetsRoot.relativize(p).toString().replace('\\', '/');
                    try {
                        additions.put(rel, Files.readAllBytes(p));
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                });
            }
        }

        Path tmp = Paths.get(JAR_PATH + ".tmp");
        try (ZipFile zf = new ZipFile(jar.toFile(), StandardCharsets.UTF_8);
             ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)), StandardCharsets.UTF_8)) {

            Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                ZipEntry entry = en.nextElement();
                String name = entry.getName();
                if (name.startsWith("META-INF/") && (name.endsWith(".SF") || name.endsWith(".RSA") || name.endsWith(".DSA"))) {
                    continue;
                }
                if (additions.containsKey(name)) {
                    continue;
                }
                byte[] data;
                try (InputStream is = zf.getInputStream(entry)) {
                    data = is.readAllBytes();
                }

                if ("version.json".equals(name)) {
                    data = patchVersionJson(data);
                } else if ("cgc.class".equals(name)) {
                    data = patchCgc(data);
                } else if ("ceg.class".equals(name)) {
                    data = patchCeg(data);
                } else if ("assets/minecraft/lang/zh_cn.json".equals(name)) {
                    data = patchLang(data, true);
                } else if ("assets/minecraft/lang/en_us.json".equals(name)) {
                    data = patchLang(data, false);
                }

                ZipEntry outEntry = new ZipEntry(name);
                zos.putNextEntry(outEntry);
                zos.write(data);
                zos.closeEntry();
            }

            for (Map.Entry<String, byte[]> e : additions.entrySet()) {
                ZipEntry outEntry = new ZipEntry(e.getKey());
                zos.putNextEntry(outEntry);
                zos.write(e.getValue());
                zos.closeEntry();
            }
        }

        Files.move(tmp, jar, StandardCopyOption.REPLACE_EXISTING);
        System.out.println("Successfully patched " + JAR_PATH + " with " + additions.size() + " new/updated entries.");
    }

    private static boolean hasCall(MethodNode mn, String owner, String name) {
        for (AbstractInsnNode insn : mn.instructions) {
            if (insn instanceof MethodInsnNode min) {
                if (owner.equals(min.owner) && name.equals(min.name)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static byte[] patchVersionJson(byte[] data) {
        String s = new String(data, StandardCharsets.UTF_8);
        s = s.replace("\"1.20.113防空加导弹更新\"", "\"1.20.114红石模板更新\"");
        System.out.println("Patched version.json");
        return s.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] patchCgc(byte[] data) {
        ClassNode cn = new ClassNode();
        new ClassReader(data).accept(cn, 0);
        for (MethodNode mn : cn.methods) {
            if ("<clinit>".equals(mn.name) && "()V".equals(mn.desc)) {
                if (!hasCall(mn, "RedstoneTemplateRegistry", "registerItems")) {
                    for (AbstractInsnNode insn : mn.instructions.toArray()) {
                        if (insn.getOpcode() == Opcodes.RETURN) {
                            mn.instructions.insertBefore(insn,
                                    new MethodInsnNode(Opcodes.INVOKESTATIC, "RedstoneTemplateRegistry", "registerItems", "()V", false));
                        }
                    }
                    System.out.println("Patched cgc.<clinit>()");
                }
            }
        }
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cn.accept(cw);
        return cw.toByteArray();
    }

    private static byte[] patchCeg(byte[] data) {
        ClassNode cn = new ClassNode();
        new ClassReader(data).accept(cn, 0);
        boolean patched = false;
        for (MethodNode mn : cn.methods) {
            // ceg.h(Lcef$d;Lcef$e;)V is the Functional Blocks tab builder lambda (BootstrapMethod #7)
            if ("h".equals(mn.name) && "(Lcef$d;Lcef$e;)V".equals(mn.desc)) {
                if (!hasCall(mn, "RedstoneTemplateRegistry", "addToFunctionalTab")) {
                    for (AbstractInsnNode insn : mn.instructions.toArray()) {
                        if (insn.getOpcode() == Opcodes.RETURN) {
                            InsnList list = new InsnList();
                            list.add(new VarInsnNode(Opcodes.ALOAD, 1));
                            list.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "RedstoneTemplateRegistry", "addToFunctionalTab", "(Lcef$e;)V", false));
                            mn.instructions.insertBefore(insn, list);
                        }
                    }
                    System.out.println("Patched ceg Functional Blocks Tab (" + mn.name + mn.desc + ")");
                }
                patched = true;
            }
        }
        if (!patched) {
            throw new IllegalStateException("Could not find ceg.h(Lcef$d;Lcef$e;)V for Functional Blocks tab!");
        }
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cn.accept(cw);
        return cw.toByteArray();
    }

    private static byte[] patchLang(byte[] data, boolean zh) {
        String s = new String(data, StandardCharsets.UTF_8).trim();
        if (!s.endsWith("}")) return data;

        Map<String, String> entries = new LinkedHashMap<>();
        for (RedstoneTemplates.TemplateDef def : RedstoneTemplates.getAll().values()) {
            String key = "item.minecraft." + def.id;
            entries.put(key, zh ? ("红石模板：" + def.cnName) : ("Redstone Template: " + def.enName));
        }

        StringBuilder sb = new StringBuilder(s.substring(0, s.length() - 1));
        for (Map.Entry<String, String> e : entries.entrySet()) {
            if (!s.contains("\"" + e.getKey() + "\"")) {
                sb.append(",\n  \"").append(e.getKey()).append("\": \"").append(e.getValue()).append("\"");
            }
        }
        sb.append("\n}");
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }
}
