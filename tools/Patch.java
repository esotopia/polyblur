import java.nio.file.*;
import java.util.List;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import jdk.internal.org.objectweb.asm.tree.analysis.*;

/**
 * Every bytecode change made to the base jar. Each edit checks how many places it matched,
 * so a different base jar fails the build instead of producing a broken mod.
 * Usage: java Patch <directory with the unpacked base jar>
 */
public class Patch implements Opcodes {
    static final String CLIENT = "org/polyfrost/polyblur/client/", CONFIG = CLIENT + "PolyBlurConfig",
            HOOKS = CLIENT + "BlurHooks", TAGS = CLIENT + "DeferredTags", MOTION = CLIENT + "blur/motion/",
            MIXIN = "org/polyfrost/polyblur/mixin/client/";
    static String root;

    public static void main(String[] args) throws Exception {
        root = args[0] + "/";
        motionVelocity();
        motionSmoother();
        motionBlur();
        nametagHooks();
    }

    /** Unity gets its own strength setting, separate from Phosphor's. */
    static void motionVelocity() throws Exception {
        ClassNode c = read(MOTION + "MotionVelocity");
        int found = 0;
        for (MethodNode m : c.methods)
            for (AbstractInsnNode i : m.instructions)
                if (i instanceof MethodInsnNode call && call.owner.equals(CONFIG) && call.name.equals("getStrength")) {
                    call.name = "getUnityStrength";
                    found++;
                }
        expect(found, 2, "strength reads");
        write(c);
    }

    /** End the smoothing tail once the mouse has really stopped. */
    static void motionSmoother() throws Exception {
        ClassNode c = read(MOTION + "MotionSmoother");
        MethodNode add = method(c, "add");
        AbstractInsnNode exit = add.instructions.getLast();
        while (exit.getOpcode() != RETURN) exit = exit.getPrevious();
        InsnList call = new InsnList();
        for (String array : new String[]{"first", "second"}) {
            call.add(new VarInsnNode(ALOAD, 0));
            call.add(new FieldInsnNode(GETFIELD, c.name, array, "[D"));
        }
        call.add(new VarInsnNode(ALOAD, 1));
        call.add(new VarInsnNode(DLOAD, 2));
        call.add(hook(HOOKS, "stopWhenIdle", "([D[D[DD)V"));
        add.instructions.insertBefore(exit, call);
        write(c);
    }

    static void motionBlur() throws Exception {
        ClassNode c = read(MOTION + "MotionBlur");
        c.fields.add(new FieldNode(ACC_PRIVATE | ACC_STATIC, "blurLoadFailed", "Z", null, null));
        int runs = 0, depthPass = 0, depthChecks = 0, dropped = 0, guards = 0;
        for (MethodNode m : c.methods) {
            for (AbstractInsnNode i : m.instructions.toArray()) {
                if (i instanceof MethodInsnNode call && call.name.equals("processLegacy$default")) {
                    // feed the new uniforms, then run the passes only when they would change something
                    AbstractInsnNode load = call;
                    while (load.getOpcode() != ALOAD) load = load.getPrevious();
                    InsnList apply = new InsnList();
                    apply.add(new VarInsnNode(ALOAD, ((VarInsnNode) load).var));
                    apply.add(hook(HOOKS, "apply", "(Lnet/minecraft/unmapped/C_64800512;)V"));
                    m.instructions.insertBefore(load, apply);
                    call.owner = HOOKS;
                    call.name = "process";
                    runs++;
                } else if (i instanceof MethodInsnNode call && call.name.equals("first")
                        && call.owner.equals("kotlin/collections/CollectionsKt")) {
                    // the depth texture belongs to the blur pass, which now follows the gamma pass
                    m.instructions.insertBefore(call, new InsnNode(ICONST_1));
                    m.instructions.set(call, new MethodInsnNode(INVOKEINTERFACE, "java/util/List", "get",
                            "(I)Ljava/lang/Object;", true));
                    depthPass++;
                } else if (i instanceof MethodInsnNode call && call.name.equals("getUsesDepth")) {
                    m.instructions.insert(call, hook(HOOKS, "needsDepth", "(Z)Z"));
                    depthChecks++;
                } else if (m.name.equals("render") && i instanceof LdcInsnNode key
                        && List.of("Jitter", "SampleScale").contains(key.cst)) {
                    // the shader no longer has these uniforms
                    AbstractInsnNode start = key.getPrevious(), end = key;
                    while (end.getOpcode() != INVOKESTATIC) end = end.getNext();
                    while (start != end) {
                        AbstractInsnNode next = start.getNext();
                        m.instructions.remove(start);
                        start = next;
                    }
                    m.instructions.remove(end);
                    dropped++;
                }
            }
            if (m.name.equals("getPostChain")) guards = loadOnce(c, m);
        }
        expect(runs, 1, "blur runs");
        expect(depthPass, 1, "depth pass");
        expect(depthChecks, 1, "depth checks");
        expect(dropped, 2, "unused uniforms");
        expect(guards, 2, "load guards");
        write(c);
    }

    /** A shader that fails to load is not retried every frame. */
    static int loadOnce(ClassNode c, MethodNode m) {
        int guards = 0;
        for (TryCatchBlockNode block : m.tryCatchBlocks) {
            if (!"java/io/IOException".equals(block.type) && !"com/google/gson/JsonSyntaxException".equals(block.type))
                continue;
            AbstractInsnNode store = block.handler;
            while (store.getOpcode() < 0) store = store.getNext();
            InsnList fail = new InsnList();
            fail.add(new InsnNode(ICONST_1));
            fail.add(new FieldInsnNode(PUTSTATIC, c.name, "blurLoadFailed", "Z"));
            m.instructions.insert(store, fail);
            guards++;
        }
        LabelNode ready = new LabelNode();
        InsnList guard = new InsnList();
        guard.add(new FieldInsnNode(GETSTATIC, c.name, "blurLoadFailed", "Z"));
        guard.add(new JumpInsnNode(IFEQ, ready));
        guard.add(new InsnNode(ACONST_NULL));
        guard.add(new InsnNode(ARETURN));
        guard.add(ready);
        guard.add(new FrameNode(F_SAME, 0, null, 0, null));
        m.instructions.insert(guard);
        return guards;
    }

    /** Hold nametags back during the world pass and draw them after the blur. */
    static void nametagHooks() throws Exception {
        String blur = MOTION + "MotionBlur";
        for (String name : new String[]{"Mixin_CaptureWorldMatrices", "Mixin_ApplyPhosphorBlur"}) {
            ClassNode c = read(MIXIN + name);
            int prepare = 0, finish = 0, end = 0;
            for (MethodNode m : c.methods) {
                for (AbstractInsnNode i : m.instructions.toArray()) {
                    if (i instanceof MethodInsnNode call && call.owner.equals(blur)) {
                        if (call.name.equals("captureWorld")) {
                            m.instructions.insert(i, hook(TAGS, "prepare", "()V"));
                            prepare++;
                        } else if (call.name.equals("render")) {
                            m.instructions.insert(i, hook(TAGS, "finish", "()V"));
                            finish++;
                        }
                    }
                    if (m.name.equals("polyblur$applyPhosphorBlur") && i.getOpcode() == RETURN) {
                        m.instructions.insertBefore(i, hook(TAGS, "endFrame", "()V"));
                        end++;
                    }
                }
            }
            if (name.endsWith("CaptureWorldMatrices")) {
                expect(prepare, 1, name);
                expect(finish, 2, name);
            } else {
                expect(finish, 1, name);
                if (end == 0) throw new IllegalStateException(name + ": no return found");
            }
            write(c);
        }
    }

    static MethodInsnNode hook(String owner, String name, String desc) {
        return new MethodInsnNode(INVOKESTATIC, owner, name, desc, false);
    }

    static MethodNode method(ClassNode c, String name) {
        return c.methods.stream().filter(m -> m.name.equals(name)).findFirst().orElseThrow();
    }

    static void expect(int found, int wanted, String what) {
        if (found != wanted) throw new IllegalStateException(what + ": expected " + wanted + ", found " + found);
    }

    // The bundled ASM predates class version 69, and nothing here uses newer class features.
    static ClassNode read(String name) throws Exception {
        byte[] bytes = Files.readAllBytes(Path.of(root + name + ".class"));
        bytes[7] = 65;
        ClassNode c = new ClassNode();
        new ClassReader(bytes).accept(c, 0);
        return c;
    }

    static void write(ClassNode c) throws Exception {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        c.accept(writer);
        byte[] bytes = writer.toByteArray();
        ClassNode check = new ClassNode();
        new ClassReader(bytes).accept(check, 0);
        for (MethodNode m : check.methods) new Analyzer<>(new BasicVerifier()).analyze(check.name, m);
        bytes[7] = 69;
        Files.write(Path.of(root + c.name + ".class"), bytes);
    }
}
