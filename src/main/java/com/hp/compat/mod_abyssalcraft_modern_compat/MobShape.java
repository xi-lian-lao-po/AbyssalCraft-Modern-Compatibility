package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

record MobShape(int width, int height, Map<String, Part> parts) {
    private static final String RENDERER = "net/minecraft/client/model/ModelRenderer";
    private static final Map<String, MobShape> SHAPES = new HashMap<>();
    record Part(int u, int v, float[] box, float[] pivot, float[] angles, String parent) {}
    static MobShape get(String name) { return Objects.requireNonNull(SHAPES.get(name), name); }

    static void initialize(String name, byte[] bytes) {
        var shape = switch (name) {
            case "ModelRemnant" -> decode(bytes, name, 30, 22);
            case "ModelGatekeeperMinion" -> decode(bytes, name, 27, 15);
            case "ModelShadowCreature" -> decode(bytes, name, 13, 0);
            case "ModelShadowMonster" -> decode(bytes, name, 21, 0);
            case "ModelShadowBeast" -> decode(bytes, name, 35, 24);
            default -> throw new IllegalArgumentException(name);
        };
        SHAPES.put(name, shape);
    }

    private static MobShape decode(byte[] bytes, String name, int expected, int edges) {
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        if (!node.name.equals("com/shinoow/abyssalcraft/client/model/entity/" + name))
            throw new IllegalArgumentException(node.name);
        var ctor = node.methods.stream().filter(m -> m.name.equals("<init>") && m.desc.equals("()V")).findFirst().orElseThrow();
        int width = 0, height = 0;
        var uv = new LinkedHashMap<String, float[]>();
        var boxes = new HashMap<String, float[]>();
        var pivots = new HashMap<String, float[]>();
        var rotations = new HashMap<String, float[]>();
        var parents = new HashMap<String, String>();
        // 仅提取字段引用旁的常量，不解释分支，不加载类，也不调用原包方法。
        for (var op : ctor.instructions) {
            var prev = op.getPrevious();
            if (op instanceof FieldInsnNode field && op.getOpcode() == PUTFIELD) {
                if (field.name.equals("field_78090_t")) width = (int)number(prev);
                if (field.name.equals("field_78089_u")) height = (int)number(prev);
                if (prev instanceof MethodInsnNode m && m.name.equals("<init>") && m.owner.equals(RENDERER))
                    uv.put(field.name, args(m, 2));
            }
            if (!(op instanceof MethodInsnNode call)) continue;
            if (call.owner.equals(node.name) && call.name.equals("setRotation")) {
                var x = prev.getPrevious().getPrevious();
                if (x.getOpcode() == FSUB) {
                    // 仆从的前臂以绝对角度减去上臂初始角，只接受已识别的两个父子组合。
                    String arm = part(call, 7), parent = part(call, 4);
                    if (!name.equals("ModelGatekeeperMinion") || !(arm.equals("leftarm2") || arm.equals("rightarm2"))
                            || !parent.equals(arm.replace('2', '1')) || !rotations.containsKey(parent)
                            || !(x.getPrevious() instanceof FieldInsnNode axis) || axis.getOpcode() != GETFIELD
                            || !axis.owner.equals(RENDERER) || !axis.name.equals("field_78795_f"))
                        throw new IllegalArgumentException("Unexpected relative angle on " + arm);
                    float absolute = number(axis.getPrevious().getPrevious().getPrevious());
                    rotations.put(arm, new float[]{absolute - rotations.get(parent)[0], number(prev.getPrevious()), number(prev)});
                } else rotations.put(part(call, 3), args(call, 3));
            }
            if (!call.owner.equals(RENDERER)) continue;
            switch (call.name) {
                case "func_78789_a" -> boxes.put(part(call, 6), args(call, 6));
                case "func_78793_a" -> pivots.put(part(call, 3), args(call, 3));
                case "func_78792_a" -> parents.put(part(call, 0), part(call, 2));
            }
        }
        if (width <= 0 || height <= 0 || uv.size() != expected || parents.size() != edges
                || !uv.keySet().equals(boxes.keySet()) || !uv.keySet().equals(pivots.keySet())
                || !uv.keySet().equals(rotations.keySet())) throw new IllegalArgumentException("Unexpected model layout " + name);
        var parts = new LinkedHashMap<String, Part>();
        uv.forEach((id, tex) -> parts.put(id, new Part((int)tex[0], (int)tex[1], boxes.get(id),
                pivots.get(id), rotations.get(id), parents.get(id))));
        return new MobShape(width, height, Collections.unmodifiableMap(parts));
    }

    private static String part(AbstractInsnNode op, int count) {
        for (int i = 0; i <= count; i++) op = op.getPrevious();
        if (op instanceof FieldInsnNode f && f.getOpcode() == GETFIELD && f.desc.equals("L" + RENDERER + ";")) return f.name;
        throw new IllegalArgumentException("Missing model field");
    }

    private static float[] args(AbstractInsnNode op, int count) {
        float[] values = new float[count];
        for (int i = count - 1; i >= 0; i--) values[i] = number(op = op.getPrevious());
        return values;
    }

    private static float number(AbstractInsnNode op) {
        if (op instanceof LdcInsnNode ld && ld.cst instanceof Number value) return value.floatValue();
        if (op instanceof IntInsnNode in && (in.getOpcode() == BIPUSH || in.getOpcode() == SIPUSH)) return in.operand;
        if (op.getOpcode() >= ICONST_M1 && op.getOpcode() <= ICONST_5) return op.getOpcode() - ICONST_0;
        if (op.getOpcode() >= FCONST_0 && op.getOpcode() <= FCONST_2) return op.getOpcode() - FCONST_0;
        throw new IllegalArgumentException("Nonconstant model parameter");
    }
}
