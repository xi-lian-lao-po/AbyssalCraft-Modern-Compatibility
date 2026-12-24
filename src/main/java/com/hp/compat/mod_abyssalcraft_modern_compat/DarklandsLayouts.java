package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.BlockPos;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;
import static com.hp.compat.mod_abyssalcraft_modern_compat.StructureData.*;

final class DarklandsLayouts {
    private static final List<String> NAMES = List.of("AChouse1", "AChouse2", "ACscion1", "ACscion2", "StructureRitualGrounds",
            "StructureCircularShrine", "StructureCircularShrineColumns", "StructureRitualGroundsColumns",
            "StructureElevatedShrine", "StructureElevatedShrineLarge");
    private static final int[] SIZES = {322,661,20,135,30,27,21,32,15,31};
    private static final int[] LOCAL = {4,4,9,4,7,11,6,7,7,7};
    private static volatile List<Layout> layouts;
    record Fixed(BlockPos point, State state, String option, int choice) {}
    record Layout(List<Fixed> fixed, List<Offset> offsets) {}
    record Axis(int base, int slot) {
        int value(int i,int j,int k) { return base + switch(slot) { case 1 -> i; case 2 -> j; case 3 -> k; default -> 0; }; }
    }
    record Offset(Axis x, Axis y, Axis z) {
        BlockPos at(int i,int j,int k) { return new BlockPos(x.value(i,j,k),y.value(i,j,k),z.value(i,j,k)); }
    }
    static Layout get(int id) { return layouts.get(id); }
    static void initialize(Map<String, byte[]> input) {
        var result = new ArrayList<Layout>();
        for (int id = 0; id < NAMES.size(); id++) {
            String name = NAMES.get(id);
            var cls = HouseReader.fields(input.get(name), "common/structures/overworld/" + name);
            var nodes = HouseReader.method(cls, "func_180709_b");
            var offsets = new ArrayList<Offset>();
            var fixed = new ArrayList<Fixed>();
            boolean rigid = id == 0 || id == 1 || id == 3;
            String option = "";
            LabelNode end = null;
            for (int p = 0; p < nodes.length; p++) {
                var op = nodes[p];
                if (end == op) { end = null; option = ""; }
                if (rigid && op instanceof JumpInsnNode branch && nodes[p-1] instanceof FieldInsnNode field
                        && field.owner.endsWith("/ACConfig")) {
                    if (branch.getOpcode() != IFEQ || end != null) throw new IllegalArgumentException(name);
                    option = field.name;
                    end = branch.label;
                }
                if (!(op instanceof MethodInsnNode call)) continue;
                if (call.name.equals("func_177982_a")) {
                    int start = p - 1;
                    while (start > 0 && !(nodes[start] instanceof VarInsnNode v && v.var == 3 && v.getOpcode() == ALOAD)) start--;
                    offsets.add(coords(id, nodes, start+1, p));
                }
                if (rigid && call.name.equals("<init>") && call.owner.equals("net/minecraft/util/math/BlockPos")) {
                    var xyz = coords(id,nodes,p-9,p).at(0,0,0).offset(offsets.get(0).at(0,0,0));
                    int finish = p+1;
                    while (finish < nodes.length && !(nodes[finish] instanceof MethodInsnNode m && m.name.equals("func_180501_a"))) finish++;
                    if (finish >= nodes.length || HouseReader.literal(nodes[finish-1]) != 2) throw new IllegalArgumentException(name);
                    fixed.add(material(nodes,p+1,finish-1,xyz,option));
                }
            }
            if ((rigid ? fixed.size() : offsets.size()) != SIZES[id] || rigid && offsets.size() != 1)
                throw new IllegalArgumentException("Unexpected darklands structure " + name);
            result.add(new Layout(List.copyOf(fixed),List.copyOf(offsets)));
        }
        layouts = List.copyOf(result);
    }
    private static Offset coords(int id, AbstractInsnNode[] nodes, int start, int end) {
        Axis[] values = new Axis[8];
        int size = 0;
        for (int p=start; p<end; p++) {
            var node = nodes[p];
            if (node instanceof LabelNode) continue;
            if (node instanceof VarInsnNode v && v.getOpcode() == ILOAD) {
                int slot = v.var - LOCAL[id];
                // 各个结构在第三重循环前缓存的中间量不同，按原包实际局部变量位置识别高度。
                int k = switch (id) {
                    case 2 -> 14;
                    case 4,7,9 -> 11;
                    case 5 -> 15;
                    case 6,8 -> 10;
                    default -> LOCAL[id] + 2;
                };
                if (slot < 0 || slot > 1 && v.var != k)
                    throw new IllegalArgumentException("Unknown coordinate in " + NAMES.get(id) + " at " + p + " local " + v.var);
                values[size++] = new Axis(0, v.var == k ? 3 : slot+1);
            } else if (node.getOpcode() == IADD) {
                Axis right = values[--size], left = values[size-1];
                values[size-1] = new Axis(left.base + right.base, left.slot + right.slot);
            } else values[size++] = new Axis(HouseReader.literal(node),0);
        }
        if (size != 3) throw new IllegalArgumentException("Invalid darklands offset");
        return new Offset(values[0],values[1],values[2]);
    }
    private static Fixed material(AbstractInsnNode[] nodes, int start, int end, BlockPos at, String option) {
        String field = null;
        int meta = 0, choice = 0;
        for (int p=start; p<end; p++) {
            var op = nodes[p];
            if (op instanceof FieldInsnNode f && f.getOpcode() == GETSTATIC && field == null) field = f.name;
            if (op instanceof MethodInsnNode call) switch (call.name) {
                case "getBrick" -> field = "random_brick";
                case "func_176203_a" -> meta = HouseReader.literal(nodes[p-1]);
                case "nextBoolean" -> choice = 2;
            }
        }
        State state = switch (Objects.requireNonNull(field)) {
            case "field_150350_a" -> new State("minecraft:air");
            case "field_150429_aA" -> meta == 5 ? new State("minecraft:redstone_torch") :
                    new State("minecraft:redstone_wall_torch", Map.of("facing",List.of("","east","west","south","north").get(meta)));
            case "field_150468_ap" -> new State("minecraft:ladder",Map.of("facing","north"));
            case "field_150325_L" -> new State("minecraft:red_wool");
            case "field_150344_f" -> new State("minecraft:oak_planks");
            case "field_150343_Z" -> new State("minecraft:obsidian");
            case "stone" -> new State(Catalog.PREFIX+"darkstone");
            case "darkstone_brick_stairs" -> State.stairs(Catalog.PREFIX+"dbstairs",meta);
            case "darkstone_brick_slab" -> new State(Catalog.PREFIX+"darkbrickslab1",Map.of("type",(meta&8)==0?"bottom":"top"));
            case "glowing_darkstone_bricks" -> new State(Catalog.PREFIX+"dsglow");
            case "random_brick" -> new State(Catalog.PREFIX+"darkstone_brick");
            default -> throw new IllegalArgumentException("Unknown original building block " + field);
        };
        if (field.equals("random_brick")) choice = 1;
        if (field.equals("field_150343_Z")) choice = 3;
        return new Fixed(at,state,option,choice);
    }
}
