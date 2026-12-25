package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.io.*;
import java.util.*;
import net.minecraft.nbt.*;
import static com.hp.compat.mod_abyssalcraft_modern_compat.Catalog.*;

final class LegacyParts {
    private static final Map<String, List<net.minecraft.core.BlockPos>> BRICKS = new HashMap<>();
    static List<net.minecraft.core.BlockPos> bricks(String part) {
        return Objects.requireNonNull(BRICKS.get("structures/" + part + ".nbt"), part);
    }
    private static final List<String> FILES = lines("structures");
    private static final List<String> DYES = List.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");

    static Set<String> paths(boolean client) {
        var paths = new HashSet<>(LegacyPack.paths(client));
        paths.addAll(FILES);
        return Set.copyOf(paths);
    }

    static Map<String, Map<String, byte[]>> server(Map<String, byte[]> input) throws IOException {
        var output = new HashMap<>(LegacyPack.server(input).get(NS));
        // 每次只展开一个部件，缓存压缩后的现代结构，等结构管理器按需读取。
        for (String path : FILES) {
            try {
                CompoundTag root = NbtIo.readCompressed(new ByteArrayInputStream(input.get(path)), NbtAccounter.unlimitedHeap());
                convert(root);
                // 现代模板加载器会重排方块，提前保留原 NBT 顺序，避免裂纹随机数落到不同位置。
                if (path.startsWith("structures/chagarothlair/")) {
                    var order = new ArrayList<net.minecraft.core.BlockPos>();
                    var palette = root.getList("palette", Tag.TAG_COMPOUND);
                    for (var entry : root.getList("blocks", Tag.TAG_COMPOUND)) {
                        var row = (CompoundTag)entry;
                        if (!palette.getCompound(row.getInt("state")).getString("Name").equals(PREFIX + "dreadbrick")) continue;
                        var pos = row.getList("pos", Tag.TAG_INT);
                        order.add(new net.minecraft.core.BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)));
                    }
                    BRICKS.put(path, List.copyOf(order));
                }
                var buffer = new ByteArrayOutputStream();
                NbtIo.writeCompressed(root, buffer);
                // 1.21.1 服务端结构模板目录改为单数 structure/。
                String outPath = path.startsWith("structures/") ? "structure/" + path.substring("structures/".length()) : path;
                output.put(outPath, buffer.toByteArray());
            } catch (RuntimeException | IOException error) {
                throw new IOException("Cannot convert original structure " + path, error);
            }
        }
        return Map.of(NS, Map.copyOf(output));
    }

    private static void convert(CompoundTag root) {
        if (!root.getList("entities", Tag.TAG_COMPOUND).isEmpty() || root.contains("palettes"))
            throw new IllegalArgumentException("Unexpected entities or multiple palettes");
        var blocks = root.getList("blocks", Tag.TAG_COMPOUND);
        var original = root.getList("palette", Tag.TAG_COMPOUND);
        var converted = new CompoundTag[original.size()];
        var doors = new HashMap<List<Integer>, CompoundTag>();
        for (int n = 0; n < original.size(); n++) {
            var state = original.getCompound(n);
            if (!state.getString("Name").matches(".*:(decorativestatue|statue|wall_banner|bed|wooden_door)"))
                converted[n] = modern(state, null);
        }
        for (var value : blocks) {
            var entry = (CompoundTag)value;
            if (original.getCompound(entry.getInt("state")).getString("Name").equals("minecraft:wooden_door")) {
                var pos = entry.getList("pos", Tag.TAG_INT);
                doors.put(List.of(pos.getInt(0), pos.getInt(1), pos.getInt(2)), original.getCompound(entry.getInt("state")));
            }
        }
        var palette = new ListTag();
        var indices = new LinkedHashMap<CompoundTag, Integer>();
        for (var value : blocks) {
            var entry = (CompoundTag)value;
            int oldIndex = entry.getInt("state");
            var old = original.getCompound(oldIndex);
            var nbt = entry.contains("nbt") ? entry.getCompound("nbt") : null;
            CompoundTag current = converted[oldIndex];
            if (current == null) {
                current = modern(old, nbt);
                if (old.getString("Name").equals("minecraft:wooden_door")) {
                    var pos = entry.getList("pos", Tag.TAG_INT);
                    var props = current.getCompound("Properties");
                    boolean upper = props.getString("half").equals("upper");
                    var pair = doors.get(List.of(pos.getInt(0), pos.getInt(1) + (upper ? -1 : 1), pos.getInt(2)));
                    if (pair == null) throw new IllegalArgumentException("Unpaired door at " + pos);
                    var other = pair.getCompound("Properties");
                    for (String prop : upper ? List.of("facing", "open") : List.of("hinge", "powered"))
                        props.putString(prop, other.getString(prop));
                }
            }
            if (nbt != null) updateTile(entry, nbt, current.getString("Name"));
            var index = indices.get(current);
            if (index == null) {
                index = palette.size();
                indices.put(current, index);
                palette.add(current);
            }
            entry.putInt("state", index);
        }
        root.put("palette", palette);
        root.putInt("DataVersion", 3465);
    }

    private static CompoundTag modern(CompoundTag original, CompoundTag tile) {
        String name = original.getString("Name");
        var p = original.getCompound("Properties").copy();
        if (name.startsWith(PREFIX)) {
            String id = name.substring(PREFIX.length());
            String type = p.getString("type");
            p.remove("type");
            id = switch (id) {
                case "stone" -> type.equals("abyssalnitestone") ? "abydreadstone" : type;
                case "cobblestone" -> type + "cobblestone";
                case "ingotblock" -> type + "block";
                case "statue", "decorativestatue" -> {
                    p.putString("facing", List.of("down", "up", "north", "south", "west", "east").get(tile.getInt("Facing")));
                    yield (id.equals("statue") ? "" : "decorative") + type + "statue";
                }
                default -> type.isEmpty() || type.equals("normal") ? id : type + "_" + id;
            };
            if (id.endsWith("slab1")) {
                p.putString("type", p.getString("half"));
                p.remove("half");
                p.remove("variant");
            }
            if (id.endsWith("stairs") || id.endsWith("fence") || id.endsWith("slab1")) p.putString("waterlogged", "false");
            if (!BLOCKS.contains(id)) throw new IllegalArgumentException("Unknown structure block " + id);
            name = PREFIX + id;
        } else {
            switch (name) {
                case "minecraft:bed" -> name = "minecraft:" + DYES.get(tile.getInt("color")) + "_bed";
                case "minecraft:wall_banner" -> name = "minecraft:" + DYES.get(15-tile.getInt("Base")) + "_wall_banner";
                case "minecraft:wooden_door" -> name = "minecraft:oak_door";
                case "minecraft:stone_button", "minecraft:wooden_button" -> {
                    if (name.equals("minecraft:wooden_button")) name = "minecraft:oak_button";
                    p.putString("face", "wall");
                }
                case "minecraft:carpet", "minecraft:stained_glass_pane" -> {
                    String color = p.getString("color");
                    p.remove("color");
                    name = "minecraft:" + (color.equals("silver") ? "light_gray" : color) + "_" + name.substring(10);
                }
                case "minecraft:torch", "minecraft:redstone_torch", "minecraft:unlit_redstone_torch" -> {
                    boolean wall = !p.getString("facing").equals("up");
                    boolean redstone = !name.equals("minecraft:torch");
                    if (redstone) p.putString("lit", String.valueOf(!name.contains("unlit")));
                    if (!wall) p.remove("facing");
                    name = "minecraft:" + (redstone ? "redstone_" : "") + (wall ? "wall_" : "") + "torch";
                }
                case "minecraft:unpowered_repeater" -> {
                    name = "minecraft:repeater";
                    p.putString("powered", "false");
                }
                case "minecraft:anvil" -> {
                    name = "minecraft:" + List.of("anvil", "chipped_anvil", "damaged_anvil").get(Integer.parseInt(p.getString("damage")));
                    p.remove("damage");
                }
                case "minecraft:chest" -> p.putString("type", "single");
                case "minecraft:furnace" -> p.putString("lit", "false");
                case "minecraft:air", "minecraft:brewing_stand", "minecraft:crafting_table", "minecraft:bookshelf",
                     "minecraft:enchanting_table", "minecraft:ladder", "minecraft:lava", "minecraft:piston_head",
                     "minecraft:redstone_wire", "minecraft:sticky_piston", "minecraft:stone_pressure_plate",
                     "minecraft:structure_block" -> {}
                default -> throw new IllegalArgumentException("Unknown original structure state " + original);
            }
            if (name.endsWith("_pane") || name.equals("minecraft:ladder") || name.equals("minecraft:chest"))
                p.putString("waterlogged", "false");
        }
        var state = new CompoundTag();
        state.putString("Name", name);
        if (!p.isEmpty()) state.put("Properties", p);
        return state;
    }

    private static void updateTile(CompoundTag entry, CompoundTag tag, String block) {
        tag.remove("ForgeCaps");
        if (block.startsWith(PREFIX)) {
            String id = block.substring(PREFIX.length());
            if (decorativeStatue(id)) {
                entry.remove("nbt");
                return;
            }
            if (activeStatue(id)) {
                tag.putString("id", PREFIX + "statue");
                tag.remove("Facing");
            } else if (ENCOUNTERS.contains(id)) tag.putString("id", PREFIX + "encounter");
            else if (id.equals("crate") || id.equals("engraver") || id.equals("crystallizer")) tag.putString("id", block);
            else throw new IllegalArgumentException("Unsupported tile " + block);
        }
        if (tag.getString("id").equals("minecraft:banner")) {
            tag.remove("Base");
            for (var pattern : tag.getList("Patterns", Tag.TAG_COMPOUND)) {
                var row = (CompoundTag)pattern;
                row.putInt("Color", 15-row.getInt("Color"));
            }
        }
        if (tag.getString("id").equals("minecraft:bed")) tag.remove("color");
        for (var raw : tag.getList("Items", Tag.TAG_COMPOUND)) {
            var stack = (CompoundTag)raw;
            String id = stack.getString("id");
            int meta = stack.getInt("Damage");
            if (id.startsWith(PREFIX)) {
                String key = id.substring(PREFIX.length());
                String item = LEGACY.getOrDefault(key + "/" + meta, meta == 0 ? key : "");
                if (!ITEMS.contains(item)) throw new IllegalArgumentException("Invalid original stack " + stack);
                stack.putString("id", PREFIX + item);
            } else if (meta != 0) throw new IllegalArgumentException("Unsupported vanilla stack " + stack);
            stack.remove("Damage");
        }
    }
}
