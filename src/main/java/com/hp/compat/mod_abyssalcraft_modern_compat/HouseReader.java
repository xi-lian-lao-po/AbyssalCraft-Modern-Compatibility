package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.hp.compat.mod_abyssalcraft_modern_compat.loader.OriginalArchive;
import java.util.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;
import static com.hp.compat.mod_abyssalcraft_modern_compat.StructureData.*;

final class HouseReader {
    private static final String POS = "net/minecraft/util/math/BlockPos";
    private static final String SOURCE = "com/shinoow/abyssalcraft/";
    record Houses(Template full, Template plain, Template cottage, Template inverted) {}

    private static ClassNode fields(byte[] bytes, String expected) {
        var data = new ClassNode();
        new ClassReader(bytes).accept(data, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        if (!data.name.equals(SOURCE + expected)) throw new IllegalArgumentException(data.name);
        return data;
    }

    private static AbstractInsnNode[] method(ClassNode owner, String name) {
        var list = owner.methods.stream().filter(m -> m.name.equals(name)).findFirst().orElseThrow().instructions;
        return Arrays.stream(list.toArray()).filter(node -> node.getOpcode() >= 0 || node instanceof LabelNode)
                .toArray(AbstractInsnNode[]::new);
    }

    private static int literal(AbstractInsnNode node) {
        if (node.getOpcode() >= ICONST_M1 && node.getOpcode() <= ICONST_5) return node.getOpcode() - ICONST_0;
        if (node instanceof IntInsnNode i && (i.getOpcode() == BIPUSH || i.getOpcode() == SIPUSH)) return i.operand;
        throw new IllegalArgumentException("Unexpected integer in house placement");
    }

    private static IllegalArgumentException invalid(String part, int index) {
        return new IllegalArgumentException("Unsupported house layout in " + part + " at instruction " + index);
    }

    static Houses parse(OriginalArchive.HouseData input) {
        ClassNode source = fields(input.building(), "common/structures/StructureHouse");
        var full = new StructureData();
        var plain = new StructureData();
        int count = 0, branches = 0;
        String[] names = {"func_180709_b", "generate2", "generate3"};
        for (int method = 0; method < names.length; method++) {
            String name = names[method];
            var nodes = method(source, name);
            int local = method == 0 ? 4 : 3;
            LabelNode end = null;
            int calls = 0;
            for (int i = 0; i < nodes.length; i++) {
                if (nodes[i] == end) end = null;
                if (nodes[i] instanceof JumpInsnNode jump) {
                    if (end != null || jump.getOpcode() != IFEQ || !(nodes[i-1] instanceof FieldInsnNode option)
                            || !option.owner.equals(SOURCE + "lib/ACConfig") || !option.name.equals("ethaxium_brick_stairs"))
                        throw invalid(name, i);
                    end = jump.label;
                    branches++;
                }
                if (!(nodes[i] instanceof MethodInsnNode call)) continue;
                if (call.owner.equals(source.name)) {
                    if (method == 2 || !call.name.equals(names[method+1])) throw invalid(name, i);
                    calls++;
                }
                if (!call.name.equals("func_180501_a")) continue;
                int p = i - 1;
                if (!call.owner.equals("net/minecraft/world/World") || literal(nodes[p--]) != 2
                        || !(nodes[p--] instanceof MethodInsnNode state)) throw invalid(name, i);
                int meta = switch (state.name) {
                    case "func_176223_P" -> 0;
                    case "func_176203_a" -> literal(nodes[p--]);
                    default -> throw invalid(name, i);
                };
                if (!(nodes[p--] instanceof FieldInsnNode block) || block.getOpcode() != GETSTATIC
                        || !(nodes[p--] instanceof MethodInsnNode ctor) || !ctor.owner.equals(POS)
                        || !ctor.name.equals("<init>") || !ctor.desc.equals("(III)V")) throw invalid(name, i);
                State value = material(block, meta);
                int[] offset = new int[3];
                for (int axis = 2; axis >= 0; axis--) {
                    int op = nodes[p--].getOpcode();
                    if (op != IADD && op != ISUB) throw invalid(name, i);
                    offset[axis] = (op == IADD ? 1 : -1) * literal(nodes[p--]);
                    if (!(nodes[p--] instanceof VarInsnNode v) || v.var != local + axis || v.getOpcode() != ILOAD)
                        throw invalid(name, i);
                }
                if (nodes[p--].getOpcode() != DUP || nodes[p].getOpcode() != NEW
                        || (end != null) != block.name.equals("ethaxium_brick_stairs")) throw invalid(name, i);
                full.put(offset[0], offset[1], offset[2], value);
                if (end == null) plain.put(offset[0], offset[1], offset[2], value);
                count++;
            }
            if (end != null || calls != (method == 2 ? 0 : 1)) throw invalid(name, nodes.length);
        }
        var enabled = full.build();
        var disabled = plain.build();
        if (branches != 42 || count != 3060 || enabled.positions().size() != 3060 || disabled.positions().size() != 2969)
            throw invalid("StructureHouse", count);
        var trigger = method(fields(input.trigger(), "common/blocks/BlockHouse"), "func_180639_a");
        return new Houses(enabled, disabled, cottage(trigger, false), cottage(trigger, true));
    }

    private static State material(FieldInsnNode field, int meta) {
        if (field.owner.equals("net/minecraft/init/Blocks")) return vanilla(field.name);
        if (!field.owner.equals(SOURCE + "api/block/ACBlocks")) throw invalid(field.owner, meta);
        if (field.name.equals("ethaxium_brick_stairs")) return State.stairs("abyssalcraft:ethaxiumbrickstairs", meta);
        if (field.name.equals("ethaxium_pillar")) return new State("abyssalcraft:ethaxiumpillar", Map.of("axis", "y"));
        return new State("abyssalcraft:" + switch (field.name) {
            case "ethaxium_brick" -> List.of("ethaxiumbrick", "chiseled_ethaxiumbrick", "cracked_ethaxiumbrick").get(meta);
            case "darkstone_brick" -> "darkstone_brick";
            case "cobblestone" -> "darkstone_cobble";
            case "stone" -> "darkstone";
            case "ethaxium_brick_fence" -> "ethaxiumfence";
            case "glowing_darkstone_bricks" -> "dsglow";
            default -> throw invalid(field.name, meta);
        });
    }

    private static State vanilla(String key) {
        return switch (key) {
            case "field_150350_a" -> new State("minecraft:air");
            case "field_150353_l" -> new State("minecraft:lava", Map.of("level", "0"));
            case "field_150355_j" -> new State("minecraft:water", Map.of("level", "0"));
            case "field_150347_e" -> new State("minecraft:cobblestone");
            case "field_150344_f" -> new State("minecraft:oak_planks");
            case "field_150476_ad" -> State.stairs("minecraft:oak_stairs", 3);
            case "field_150446_ar" -> State.stairs("minecraft:cobblestone_stairs", 3);
            case "field_150348_b" -> new State("minecraft:stone");
            case "field_150364_r" -> new State("minecraft:oak_log", Map.of("axis", "y"));
            default -> throw invalid(key, 0);
        };
    }

    // 只提取放置点附近的整型坐标表达式和固定矩形的上下界，绝不调用旧类的方法。
    private static int coordinate(AbstractInsnNode[] nodes, int from, int to, int i, int j) {
        int[] terms = new int[8];
        int size = 0;
        for (int p = from; p < to; p++) {
            var node = nodes[p];
            if (node instanceof VarInsnNode v && v.getOpcode() == ILOAD) {
                terms[size++] = switch (v.var) { case 15, 16, 17 -> 0; case 18 -> i; case 19 -> j; default -> throw invalid("axis", p); };
            } else if (node.getOpcode() == IADD || node.getOpcode() == ISUB || node.getOpcode() == IMUL) {
                int b = terms[--size], a = terms[size-1];
                terms[size-1] = node.getOpcode() == IADD ? a+b : node.getOpcode() == ISUB ? a-b : a*b;
            } else terms[size++] = literal(node);
        }
        if (size != 3) throw invalid("xyz", from);
        return (terms[0] & 255) << 16 | (terms[1] & 255) << 8 | (terms[2] & 255);
    }

    private static Template cottage(AbstractInsnNode[] nodes, boolean inverse) {
        List<State> palette = new ArrayList<>();
        var out = new StructureData();
        LabelNode[] ends = new LabelNode[2];
        int[] bounds = new int[2];
        int count = 0, start = -1;
        for (int p = 0; p < nodes.length; p++) {
            var node = nodes[p];
            if (node instanceof FieldInsnNode field && field.owner.equals("net/minecraft/init/Blocks"))
                palette.add(vanilla(field.name));
            for (int k = 0; k < 2; k++) if (node == ends[k]) { bounds[k] = 0; ends[k] = null; }
            if (node instanceof JumpInsnNode jump && jump.getOpcode() == IF_ICMPGT) {
                int axis = ((VarInsnNode) nodes[p-2]).var - 18;
                bounds[axis] = literal(nodes[p-1]);
                if (bounds[axis] > 4 || bounds[axis] < 1) throw invalid("cottage bounds", p);
                ends[axis] = jump.label;
            }
            if (node instanceof TypeInsnNode t && t.getOpcode() == NEW && t.desc.equals(POS)) start = p + 2;
            if (!(node instanceof MethodInsnNode call) || !call.name.equals("func_180501_a")) continue;
            if (start < 0 || !(nodes[p-3] instanceof MethodInsnNode pos) || !pos.owner.equals(POS)
                    || !(nodes[p-2] instanceof VarInsnNode v) || v.var < 11 || v.var > 14 || literal(nodes[p-1]) != 2)
                throw invalid("cottage", p);
            State state = palette.get((v.var-11)*2 + (inverse ? 0 : 1));
            for (int i = 0; i <= bounds[0]; i++) for (int j = 0; j <= bounds[1]; j++) {
                int point = coordinate(nodes, start, p-3, i, j);
                out.put((byte)(point >> 16), (byte)(point >> 8), (byte)point, state);
                count++;
            }
            start = -1;
        }
        if (palette.size() != 8 || count < 100) throw invalid("cottage", count);
        return out.build();
    }
}
