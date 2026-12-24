package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

record MobShape(int width, int height, Map<String, Part> parts) {
    private static final String RENDERER = "net/minecraft/client/model/ModelRenderer";
    private static final Map<String, MobShape> SHAPES = new HashMap<>();
    record Part(int u, int v, float[] box, float[] pivot, float[] angles, String parent, boolean mirror) {}
    static MobShape get(String name) { return Objects.requireNonNull(SHAPES.get(name), name); }

    static void initialize(String name, byte[] bytes) {
        if (name.equals("TileEntityMaterializer")) {
            MaterializerText.initialize(bytes);
            return;
        }
        var shape = switch (name) {
            case "ModelShubOffspring" -> decode(bytes, name, 126, 125);
            case "ModelLesserShoggoth" -> decode(bytes, name, 150, 148);
            case "ModelJzahar" -> decode(bytes, name, 54, 12);
            case "ModelDreadling" -> decode(bytes, name, 6, 0);
            case "ModelChagaroth" -> decode(bytes, name, 107, 51);
            case "ModelDreadSpawn" -> decode(bytes, name, 20, 16);
            case "ModelChagarothFist" -> decode(bytes, name, 22, 0);
            case "ModelChagarothSpawn" -> decode(bytes, name, 21, 0);
            case "ModelSacthoth" -> decode(bytes, name, 61, 52);
            case "ModelSkeletonGoliath" -> decode(bytes, name, 72, 27);
            case "ModelDGhead" -> decode(bytes, name, 7, 0);
            case "ModelDG" -> decode(bytes, name, 34, 16);
            case "ModelDGArmor" -> decode(bytes, name, 1, 0);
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
        String folder = name.equals("ModelDGhead") ? "block/" : "entity/";
        if (!node.name.equals("com/shinoow/abyssalcraft/client/model/" + folder + name))
            throw new IllegalArgumentException(node.name);
        boolean armor = name.equals("ModelDGArmor");
        boolean expanded = name.equals("ModelDG") || armor;
        // 巨人渲染器固定选择带骨棒的构造分支，重复绑定的同一块下颚仅保留一份。
        String signature = (name.equals("ModelSkeletonGoliath") || name.equals("ModelJzahar")) ? "(Z)V" : expanded ? "(F)V" : "()V";
        var ctor = node.methods.stream().filter(m -> m.name.equals("<init>") && m.desc.equals(signature)).findFirst().orElseThrow();
        int width = armor ? get("ModelDG").width() : 0;
        int height = armor ? get("ModelDG").height() : 0;
        var uv = new LinkedHashMap<String, float[]>();
        var boxes = new HashMap<String, float[]>();
        var pivots = new HashMap<String, float[]>();
        var rotations = new HashMap<String, float[]>();
        var parents = new HashMap<String, String>();
        var mirrors = new HashSet<String>();
        boolean shoggoth = name.equals("ModelLesserShoggoth");
        boolean offspring = name.equals("ModelShubOffspring") || shoggoth;
        // 仅提取字段引用旁的常量，不解释分支，不加载类，也不调用原包方法。
        for (var op : ctor.instructions) {
            var prev = op.getPrevious();
            if (op instanceof FieldInsnNode field && op.getOpcode() == PUTFIELD) {
                if (field.owner.equals(RENDERER) && field.name.equals("field_78809_i") && prev.getOpcode() == ICONST_1)
                    mirrors.add(part(field, 1));
                if (field.name.equals("field_78090_t")) width = (int)number(prev);
                if (field.name.equals("field_78089_u")) height = (int)number(prev);
                if (prev instanceof MethodInsnNode m && m.name.equals("<init>") && m.owner.equals(RENDERER))
                    uv.put(field.name, args(m, 2));
            }
            if (!(op instanceof MethodInsnNode call)) continue;
            if (call.owner.equals(node.name) && (call.name.equals("setRotation") || offspring && call.name.equals("setRotateAngle"))) {
                var x = prev.getPrevious().getPrevious();
                if (x.getOpcode() == FSUB) {
                    // 原模型用绝对角减去上臂初始角，只接受各自的前臂和上臂组合。
                    String arm = part(call, 7), parent = part(call, 4);
                    boolean valid = switch (name) {
                        case "ModelGatekeeperMinion" -> arm.equals("leftarm2") || arm.equals("rightarm2");
                        case "ModelDG" -> arm.equals("larm2") || arm.equals("rarm2");
                        default -> false;
                    };
                    if (!valid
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
                case "func_78790_a" -> {
                    if (offspring ? prev.getOpcode() != FCONST_0 :
                            !expanded || !(prev instanceof VarInsnNode v) || v.getOpcode() != FLOAD || v.var != 1)
                        throw new IllegalArgumentException("Unexpected cube inflation in " + name);
                    boxes.put(part(call, 7), args(prev, 6));
                }
                case "func_78789_a" -> boxes.put(part(call, 6), args(call, 6));
                case "func_78793_a" -> pivots.put(part(call, 3), args(call, 3));
                case "func_78792_a" -> parents.put(part(call, 0), part(call, 2));
            }
        }
        if (offspring) {
            if (mirrors.size() != (shoggoth ? 50 : 61) || rotations.size() != (shoggoth ? 104 : 101))
                throw new IllegalArgumentException("Unexpected pose for " + name);
            for (String id : uv.keySet()) rotations.putIfAbsent(id, new float[3]);
        }
        if (expanded) {
            if (rotations.size() != (armor ? 0 : 14)) throw new IllegalArgumentException("Unexpected pose " + name);
            for (String id : uv.keySet()) rotations.putIfAbsent(id, new float[3]);
        }
        if (width <= 0 || height <= 0 || uv.size() != expected || parents.size() != edges
                || !uv.keySet().equals(boxes.keySet()) || !uv.keySet().equals(pivots.keySet())
                || !uv.keySet().equals(rotations.keySet())) throw new IllegalArgumentException("Unexpected model layout " + name);
        var parts = new LinkedHashMap<String, Part>();
        uv.forEach((id, tex) -> parts.put(id, new Part((int)tex[0], (int)tex[1], boxes.get(id),
                pivots.get(id), rotations.get(id), parents.get(id), mirrors.contains(id))));
        if (armor) parts.putAll(get("ModelDG").parts());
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
