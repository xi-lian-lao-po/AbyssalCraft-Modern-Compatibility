package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

// 仅解析固定版本填充调用的坐标和方块常量。循环次数、随机选择和地形判定由现代生成器负责。
final class MineTemplates {
    private static final String PREFIX = "com/shinoow/abyssalcraft/common/structures/dreadlands/mineshaft/StructureDreadlandsMinePieces$";
    private static volatile MineTemplates current;
    private final Map<String, List<Fill>> shapes = new HashMap<>();
    private final Map<Size, Pattern> cache = new ConcurrentHashMap<>();
    record Size(String kind, int width, int height, int length) {}
    record Placement(int x, int y, int z, String block) {}
    record Pattern(CompoundTag nbt, List<Placement> cells) {}
    private record Fill(String block, List<AbstractInsnNode> args, boolean dome) {}
    static void initialize(Map<String, byte[]> data) {
        var mine = new MineTemplates();
        for (String kind : List.of("Corridor", "Room", "Stairs", "Cross")) mine.extract(kind, data.get(kind));
        mine.pattern("stairs", 3, 8, 9);
        mine.pattern("beam", 3, 3, 1);
        mine.pattern("short_beam", 3, 3, 1);
        mine.pattern("cross", 5, 3, 5);
        mine.pattern("double_cross", 5, 7, 5);
        for (int sections = 1; sections <= 4; sections++) mine.pattern("passage", 3, 3, sections * 5);
        current = mine;
    }
    static Pattern get(String kind, int w, int h, int l) {
        return current.pattern(kind, w, h, l);
    }
    private Pattern pattern(String kind, int w, int h, int l) {
        if (w < 1 || h < 1 || l < 1 || w > 20 || h > 12 || l > 20)
            throw new IllegalArgumentException("Invalid mineshaft dimensions");
        return cache.computeIfAbsent(new Size(kind, w, h, l), this::make);
    }
    private void extract(String kind, byte[] bytes) {
        var cls = new ClassNode();
        new ClassReader(bytes).accept(cls, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        if (!cls.name.equals(PREFIX + kind)) throw new IllegalArgumentException(cls.name);
        var method = cls.methods.stream().filter(m -> m.name.equals("func_74875_a")).findFirst().orElseThrow();
        var fills = new ArrayList<Fill>();
        for (var insn : method.instructions) {
            if (!(insn instanceof MethodInsnNode call)) continue;
            boolean dome = call.name.equals("func_180777_a");
            if (!dome && !call.name.equals("func_175804_a")) continue;
            var state = call.getPrevious().getPrevious().getPrevious();
            if (!dome) state = state.getPrevious().getPrevious();
            if (!(state instanceof FieldInsnNode field) || state.getOpcode() != GETSTATIC)
                throw new IllegalArgumentException("Unexpected mineshaft palette");
            String name = switch (field.name) {
                case "field_150350_a" -> "minecraft:air";
                case "dreadlands_wood_fence" -> Catalog.PREFIX + "drtfence";
                case "dreadlands_planks" -> Catalog.PREFIX + "dreadplanks";
                case "dreadlands_grass" -> Catalog.PREFIX + "dreadgrass";
                default -> throw new IllegalArgumentException(field.name);
            };
            var args = new ArrayList<AbstractInsnNode>();
            for (var op = state.getPrevious(); !(op instanceof VarInsnNode v && v.getOpcode() == ALOAD && v.var == 3); op = op.getPrevious()) {
                if (op.getOpcode() >= 0) args.add(op);
                if (args.size() > 64) throw new IllegalArgumentException("Unexpected mineshaft coordinates");
            }
            Collections.reverse(args);
            fills.add(new Fill(name, List.copyOf(args), dome));
        }
        int expected = switch (kind) {
            case "Room" -> 4;
            case "Cross" -> 11;
            case "Stairs" -> 3;
            case "Corridor" -> 6;
            default -> throw new IllegalArgumentException(kind);
        };
        if (fills.size() != expected) throw new IllegalArgumentException("Invalid fill count " + kind + " " + fills.size());
        shapes.put(kind, List.copyOf(fills));
    }
    private static int[] bounds(Fill fill, Size shape, int step) {
        int[] v = new int[16];
        int top = 0;
        for (int i = 0; i < fill.args.size(); i++) {
            var op = fill.args.get(i);
            int code = op.getOpcode();
            if (code >= ICONST_M1 && code <= ICONST_5) v[top++] = code - ICONST_0;
            else if (code == BIPUSH || code == SIPUSH) v[top++] = ((IntInsnNode)op).operand;
            else if (code == GETFIELD) {
                String field = ((FieldInsnNode)op).name;
                if (!field.equals("field_74887_e")) v[top++] = switch (field) {
                    case "field_78897_a", "field_78895_b", "field_78896_c" -> 0;
                    case "field_78893_d" -> shape.width - 1;
                    case "field_78894_e" -> shape.height - 1;
                    case "field_78892_f" -> shape.length - 1;
                    default -> throw new IllegalArgumentException(field);
                };
            } else if (code == ILOAD) {
                int index = ((VarInsnNode)op).var;
                if (index == 4) v[top++] = shape.kind.equals("stairs") ? step : shape.length - 1;
                else if (index == 6) v[top++] = 0;
                else throw new IllegalArgumentException("Invalid mine coordinate index");
            } else if (code == IADD || code == ISUB) {
                int rhs = v[--top];
                v[top-1] += code == IADD ? rhs : -rhs;
            } else if (op instanceof MethodInsnNode m && m.owner.equals("java/lang/Math") && m.name.equals("min") && m.desc.equals("(II)I")) {
                int rhs = v[--top];
                v[top-1] = Math.min(v[top-1], rhs);
            } else if (code == IF_ICMPGE && shape.kind.equals("stairs") && fill.args.get(i+1).getOpcode() == ICONST_1
                    && fill.args.get(i+2).getOpcode() == GOTO && fill.args.get(i+3).getOpcode() == ICONST_0) {
                int limit = v[--top];
                v[top-1] = v[top-1] < limit ? 1 : 0;
                i += 3;
            } else if (code != ALOAD) throw new IllegalArgumentException("Unsupported mine operand " + code);
        }
        if (top != 6) throw new IllegalArgumentException("Invalid mine box");
        return v;
    }
    private void fill(StructureData data, Size shape, String section, int index, int step) {
        var fill = shapes.get(section).get(index);
        var b = bounds(fill, shape, step);
        var state = new StructureData.State(fill.block);
        float rx = (b[3]-b[0]+1) * .5F, rz = (b[5]-b[2]+1) * .5F;
        for (int y = b[1]; y <= b[4]; y++) for (int x = b[0]; x <= b[3]; x++) for (int z = b[2]; z <= b[5]; z++) {
            if (fill.dome) {
                float dx = (x-b[0]-rx) / rx, dz = (z-b[2]-rz) / rz, dy = (float)(y-b[1]) / (b[4]-b[1]+1);
                if (dx*dx + dy*dy + dz*dz > 1.05F) continue;
            }
            data.put(x, y, z, state);
        }
    }
    private Pattern make(Size shape) {
        var data = new StructureData();
        switch (shape.kind) {
            case "room" -> {
                for (int i : new int[]{0,1,3}) fill(data, shape, "Room", i, 0);
            }
            case "door" -> fill(data, shape, "Room", 2, 0);
            case "passage" -> fill(data, shape, "Corridor", 0, 0);
            case "short_beam", "beam" -> {
                for (int i : new int[]{0,1}) fill(data, shape, "Corridor", i + 1, 0);
                if (shape.kind.equals("beam")) fill(data, shape, "Corridor", 5, 0);
                else for (int i = 3; i <= 4; i++) fill(data, shape, "Corridor", i, 0);
            }
            case "cross", "double_cross" -> {
                for (int i = shape.height == 7 ? 0 : 5; i < (shape.height == 7 ? 5 : 7); i++) fill(data, shape, "Cross", i, 0);
                for (int i = 7; i < 11; i++) fill(data, shape, "Cross", i, 0);
            }
            case "stairs" -> {
                for (int i = 0; i < 2; i++) fill(data, shape, "Stairs", i, 0);
                for (int i = 0; i < 5; i++) fill(data, shape, "Stairs", 2, i);
            }
            default -> throw new IllegalArgumentException(shape.kind);
        }
        var template = data.build();
        var nbt = template.data();
        var palette = nbt.getListOrEmpty("palette");
        var cells = new ArrayList<Placement>();
        var min = template.min();
        for (Tag entry : nbt.getListOrEmpty("blocks")) {
            if (!(entry instanceof CompoundTag block)) continue;
            var p = block.getListOrEmpty("pos");
            cells.add(new Placement(p.getIntOr(0, 0) + min.x(), p.getIntOr(1, 0) + min.y(), p.getIntOr(2, 0) + min.z(),
                    palette.getCompoundOrEmpty(block.getIntOr("state", 0)).getStringOr("Name", "")));
        }
        return new Pattern(nbt, List.copyOf(cells));
    }
}
