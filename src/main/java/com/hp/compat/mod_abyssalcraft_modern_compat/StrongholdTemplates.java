package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;
import static com.hp.compat.mod_abyssalcraft_modern_compat.StrongholdPlan.*;

final class StrongholdTemplates {
    private static final String ROOT = "com/shinoow/abyssalcraft/common/structures/abyss/stronghold/StructureAbyStrongholdPieces$";
    private static final Map<String, Integer> COUNTS = Map.ofEntries(
            Map.entry("Stairs",20), Map.entry("Straight",5), Map.entry("PortalRoom",60), Map.entry("ChestCorridor",10),
            Map.entry("RoomCrossing",56), Map.entry("StairsStraight",9), Map.entry("Prison",15), Map.entry("LeftTurn",4),
            Map.entry("RightTurn",4), Map.entry("Stronghold",30), Map.entry("Crossing",20), Map.entry("Corridor",15));
    private static volatile StrongholdTemplates instance;
    private final Map<String, List<Rule>> rules = new HashMap<>();
    private final Map<Key, Layer> cache = new ConcurrentHashMap<>();
    record Cell(int x, int y, int z, String id, String facing, String half, boolean edge) {}
    record Layer(CompoundTag data, List<Cell> cells, boolean random, boolean existingOnly, String option) {}
    private record Key(String name, int index, int i, int j) {}
    private record Rule(String name, int index, String state, String facing, String half, boolean random,
                        boolean existingOnly, int[] base, int[] first, int[] second) {}
    static void initialize(Map<String, byte[]> sources) {
        var result = new StrongholdTemplates();
        COUNTS.forEach((name, count) -> result.read(name, count, sources.get(name)));
        instance = result;
    }
    // 限于坐标字面量和两个循环变量的一次式，不解析或调用任何旧方法体。
    private static final class Cursor {
        AbstractInsnNode op;
        final String name;
        final int i, j;
        Cursor(String name, AbstractInsnNode op, int i, int j) {
            this.name = name;
            this.op = op;
            this.i = i;
            this.j = j;
        }
        AbstractInsnNode take() {
            var result = op;
            do { op = op.getPrevious(); } while (op != null && op.getOpcode() < 0);
            return result;
        }
        int number() {
            var node = take();
            int c = node.getOpcode();
            if (c >= ICONST_M1 && c <= ICONST_5) return c - ICONST_0;
            if (node instanceof IntInsnNode n && (c == BIPUSH || c == SIPUSH)) return n.operand;
            if (c == IADD || c == ISUB) {
                int right = number(), left = number();
                return left + (c == IADD ? right : -right);
            }
            if (node instanceof VarInsnNode v && c == ILOAD) {
                if (name.equals("Stronghold") && v.var >= 5 && v.var <= 7) return 0;
                if (name.equals("PortalRoom") && v.var == 4) return 6;
                if (name.equals("PortalRoom") && (v.var == 5 || v.var == 7)) return i;
                if (v.var == 4) return i;
                if (v.var == 5) return j;
            }
            throw new IllegalArgumentException("Unknown stronghold coordinate " + name + " " + c);
        }
        int[] box(String call) {
            int size = switch (call) {
                case "func_175804_a" -> { for (int k=0;k<5;k++) take(); yield 6; }
                case "func_74882_a" -> { for (int k=0;k<3;k++) take(); yield 6; }
                case "func_175811_a", "func_186167_a" -> { take(); yield 3; }
                case "placeDoor" -> 3;
                default -> throw new IllegalArgumentException(call);
            };
            int[] result = new int[6];
            for (int v = size - 1; v >= 0; v--) result[v] = number();
            if (size == 3) System.arraycopy(result, 0, result, 3, 3);
            return result;
        }
    }
    private void read(String name, int count, byte[] bytes) {
        var cls = new ClassNode();
        new ClassReader(bytes).accept(cls, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        if (!cls.name.equals(ROOT + name)) throw new IllegalArgumentException(cls.name);
        String methodName = name.equals("Stronghold") ? "placeDoor" : "func_74875_a";
        var method = cls.methods.stream().filter(m -> m.name.equals(methodName)).findFirst().orElseThrow();
        var list = new ArrayList<Rule>();
        for (var op : method.instructions) {
            if (!(op instanceof MethodInsnNode call) || !Set.of("func_175804_a","func_74882_a","func_175811_a",
                    "func_186167_a","placeDoor").contains(call.name)) continue;
            var cur = new Cursor(name, call.getPrevious(), 0, 0);
            int[] base = cur.box(call.name);
            int[] first = new Cursor(name, call.getPrevious(), 1, 0).box(call.name);
            int[] second = new Cursor(name, call.getPrevious(), 0, 1).box(call.name);
            boolean random = call.name.equals("func_74882_a");
            boolean existingOnly = random && call.getPrevious().getPrevious().getPrevious().getOpcode() == ICONST_1;
            String id, facing = "", half = "";
            if (random) id = "abybrick";
            else if (call.name.equals("func_175804_a")) id = block(((FieldInsnNode)call.getPrevious().getPrevious()
                    .getPrevious().getPrevious().getPrevious()).name);
            else if (call.name.equals("placeDoor")) id = switch (((FieldInsnNode)cur.op).name) {
                case "OPENING" -> "#open";
                case "GRATES" -> "#grate";
                case "field_143013_d" -> "#entry";
                default -> throw new IllegalArgumentException(name);
            };
            else if (call.name.equals("func_186167_a")) id = "#chest";
            else if (cur.op instanceof VarInsnNode v && v.getOpcode() == ALOAD) {
                switch (name) {
                    case "PortalRoom" -> { id = "abystairs"; facing = "north"; }
                    case "StairsStraight" -> { id = "abyssalcobblestonestairs"; facing = "south"; }
                    case "Prison" -> { id = "minecraft:iron_door"; facing = "west"; half = v.var == 5 ? "upper" : "lower"; }
                    case "RoomCrossing" -> { id = "minecraft:ladder"; facing = "west"; }
                    default -> throw new IllegalArgumentException("Unknown stronghold block variable " + name);
                }
            } else {
                String material = null;
                for (int k = 0; k < 12 && cur.op != null; k++) {
                    var prev = cur.take();
                    if (prev instanceof IntInsnNode n && n.operand == 8) half = "upper";
                    if (!(prev instanceof FieldInsnNode field)) continue;
                    if (field.owner.equals("net/minecraft/util/EnumFacing")) facing = field.name.toLowerCase(Locale.ROOT);
                    if (field.name.equals("UPPER")) half = "upper";
                    if (field.owner.equals("net/minecraft/init/Blocks") || field.owner.endsWith("/ACBlocks")) {
                        material = block(field.name);
                        break;
                    }
                }
                id = Objects.requireNonNull(material, name);
                if (id.equals("minecraft:torch") && !facing.isEmpty()) id = "minecraft:wall_torch";
                if (id.endsWith("door") || id.equals("door_dlt")) {
                    if (half.isEmpty()) half = "lower";
                    if (facing.isEmpty()) facing = "north";
                }
            }
            if (!id.contains(":") && !id.startsWith("#")) id = Catalog.PREFIX + id;
            list.add(new Rule(name, list.size(), id, facing, half, random, existingOnly, base, first, second));
        }
        if (list.size() != count) throw new IllegalArgumentException("Unexpected piece size " + name + " " + list.size());
        rules.put(name, List.copyOf(list));
    }
    private static String block(String name) {
        return switch (name) {
            case "field_150350_a" -> "minecraft:air";
            case "field_150454_av" -> "minecraft:iron_door";
            case "field_150478_aa" -> "minecraft:torch";
            case "field_150358_i" -> "minecraft:water";
            case "abyssal_stone_brick" -> "abybrick";
            case "abyssal_stone_brick_fence" -> "abyfence";
            case "abyssal_stone_brick_slab" -> "abyslab1";
            case "abyslab2" -> "abyslab1";
            case "abyssal_stone_button" -> "abybutton";
            case "cobblestone" -> "abyssalcobblestone";
            case "darklands_oak_door" -> "door_dlt";
            case "darklands_oak_planks" -> "dltplank";
            case "dreadlands_infused_powerstone" -> "psdl";
            case "liquid_coralium" -> "cwater";
            default -> throw new IllegalArgumentException("Unknown stronghold block " + name);
        };
    }
    private static int[] coordinates(Rule r, int i, int j) {
        int[] b = new int[6];
        for (int k = 0; k < 6; k++) b[k] = r.base[k] + i * (r.first[k] - r.base[k]) + j * (r.second[k] - r.base[k]);
        return b;
    }
    private Layer layer(Key key) {
        Rule r = rules.get(key.name).get(key.index);
        int[] b = coordinates(r, key.i, key.j);
        var data = new StructureData();
        var properties = new LinkedHashMap<String, String>();
        if (!r.facing.isEmpty()) properties.put("facing", r.facing);
        if (!r.half.isEmpty()) properties.put("half", r.half);
        if (r.name.equals("Crossing") && r.index == 19) properties.put("type", "double");
        var material = new StructureData.State(r.state, properties);
        for (int y = b[1]; y <= b[4]; y++) for (int x = b[0]; x <= b[3]; x++) for (int z = b[2]; z <= b[5]; z++) {
            boolean edge = x == b[0] || x == b[3] || y == b[1] || y == b[4] || z == b[2] || z == b[5];
            data.put(x,y,z,r.random && !edge ? new StructureData.State("minecraft:air") : material);
        }
        var template = data.build();
        var nbt = template.data();
        var palette = nbt.getListOrEmpty("palette");
        var result = new ArrayList<Cell>();
        for (var tag : nbt.getListOrEmpty("blocks")) {
            if (!(tag instanceof CompoundTag block)) continue;
            var p = block.getListOrEmpty("pos");
            var state = palette.getCompoundOrEmpty(block.getIntOr("state", 0));
            String id = state.getStringOr("Name", "");
            var props = state.getCompoundOrEmpty("Properties");
            result.add(new Cell(p.getIntOr(0, 0)+b[0],p.getIntOr(1, 0)+b[1],p.getIntOr(2, 0)+b[2],id,props.getStringOr("facing", ""),
                    props.contains("type") ? props.getStringOr("type", "") : props.getStringOr("half", ""), !id.equals("minecraft:air")));
        }
        String option = switch (r.state) {
            case "abyssalcraft:abyslab1" -> "abyssal_stone_brick_slab";
            case "abyssalcraft:abystairs" -> "abyssal_stone_brick_stairs";
            case "abyssalcraft:abyssalcobblestonestairs" -> "abyssal_cobblestone_stairs";
            default -> "";
        };
        return new Layer(nbt, List.copyOf(result), r.random, r.existingOnly, option);
    }
    interface Sink {
        void place(Layer layer, int x, int y, int z);
        void chest(int x, int y, int z);
    }
    static void place(Room room, Sink target) {
        new Assembly(instance, room, target).build();
    }
    private record Assembly(StrongholdTemplates library, Room room, Sink target) {
        private void emit(String source, int k, int i, int j, int x, int y, int z) {
            var rule = library.rules.get(source).get(k);
            if (rule.state.startsWith("#")) {
                int[] pos = coordinates(rule, i, j);
                if (rule.state.equals("#chest")) target.chest(pos[0],pos[1],pos[2]);
                else {
                    int door = rule.state.equals("#open") ? 0 : rule.state.equals("#grate") ? 2 : room.door();
                    int first = switch (door) { case 0 -> 0; case 1 -> 1; case 2 -> 10; default -> 19; };
                    int end = switch (door) { case 0 -> 1; case 1 -> 10; case 2 -> 19; default -> 30; };
                    for (int n = first; n < end; n++) emit("Stronghold", n, 0, 0, pos[0], pos[1], pos[2]);
                }
                return;
            }
            var layer = library.cache.computeIfAbsent(new Key(source, k, i, j), library::layer);
            if (layer.option.isEmpty() || ModuleOption.enabled(layer.option)) target.place(layer,x,y,z);
        }
        private void run(int from, int last, int i) {
            for (int k = from; k <= last; k++) emit(room.type().name(), k, i, 0, 0, 0, 0);
        }
        private void build() {
            switch (room.type()) {
                case Stairs, Prison -> run(0, COUNTS.get(room.type().name()) - 1, 0);
                case Straight -> {
                    run(0,2,0);
                    if (room.has(1)) run(3,3,0);
                    if (room.has(2)) run(4,4,0);
                }
                case LeftTurn, RightTurn -> {
                    run(0,1,0);
                    boolean left = room.facing() != net.minecraft.core.Direction.NORTH && room.facing() != net.minecraft.core.Direction.EAST;
                    int k = left ? 2 : 3;
                    run(k,k,0);
                }
                case Crossing -> {
                    run(0,1,0);
                    int[] flags = {1,4,2,8};
                    for (int k = 0; k < 4; k++) if (room.has(flags[k])) run(k+2,k+2,0);
                    run(6,19,0);
                }
                case PortalRoom -> {
                    run(0,11,0);
                    for (int i=3; i<14; i+=2) run(12,13,i);
                    for (int i=2; i<9; i+=2) run(14,14,i);
                    run(15,17,0);
                    for (int i=4; i<=6; i++) run(18,20,i);
                    run(21,59,0);
                }
                case ChestCorridor -> {
                    run(0,7,0);
                    for (int i=2; i<=4; i++) run(8,8,i);
                    run(9,9,0);
                }
                case RoomCrossing -> {
                    run(0,4,0);
                    switch (room.options()) {
                        case 0 -> run(5,19,0);
                        case 1 -> {
                            for (int i=0; i<5; i++) run(20,23,i);
                            run(24,27,0);
                        }
                        case 2 -> {
                            for (int i=1; i<=9; i++) run(28,29,i);
                            for (int i=1; i<=9; i++) run(30,31,i);
                            run(32,39,0);
                            for (int i=1; i<=3; i++) run(40,43,i);
                            run(44,44,0);
                            for (int i=2; i<=8; i++) {
                                run(45,46,i);
                                if (i<=3 || i>=7) run(47,49,i);
                                run(50,51,i);
                            }
                            run(52,55,0);
                        }
                    }
                }
                case StairsStraight -> {
                    run(0,2,0);
                    for (int i=0; i<6; i++) run(3,i<5 ? 8 : 5,i);
                }
                case Corridor -> {
                    for (int i=0; i<room.length(); i++) {
                        run(0,4,i);
                        for (int j=1; j<=3; j++) for (int k=5; k<=9; k++) emit("Corridor",k,i,j,0,0,0);
                        run(10,14,i);
                    }
                }
            }
        }
    }
}
