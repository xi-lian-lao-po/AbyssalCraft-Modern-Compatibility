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
                    var palette = root.getListOrEmpty("palette");
                    for (var entry : root.getListOrEmpty("blocks")) {
                        if (!(entry instanceof CompoundTag row)) continue;
                        if (!palette.getCompoundOrEmpty(row.getIntOr("state", 0)).getStringOr("Name", "").equals(PREFIX + "dreadbrick")) continue;
                        var pos = row.getListOrEmpty("pos");
                        order.add(new net.minecraft.core.BlockPos(pos.getIntOr(0, 0), pos.getIntOr(1, 0), pos.getIntOr(2, 0)));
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
        if (!root.getListOrEmpty("entities").isEmpty() || root.contains("palettes"))
            throw new IllegalArgumentException("Unexpected entities or multiple palettes");
        var blocks = root.getListOrEmpty("blocks");
        var original = root.getListOrEmpty("palette");
        var converted = new CompoundTag[original.size()];
        var doors = new HashMap<List<Integer>, CompoundTag>();
        for (int n = 0; n < original.size(); n++) {
            var state = original.getCompoundOrEmpty(n);
            if (!state.getStringOr("Name", "").matches(".*:(decorativestatue|statue|wall_banner|bed|wooden_door)"))
                converted[n] = modern(state, null);
        }
        for (var value : blocks) {
            if (!(value instanceof CompoundTag entry)) continue;
            if (original.getCompoundOrEmpty(entry.getIntOr("state", 0)).getStringOr("Name", "").equals("minecraft:wooden_door")) {
                var pos = entry.getListOrEmpty("pos");
                doors.put(List.of(pos.getIntOr(0, 0), pos.getIntOr(1, 0), pos.getIntOr(2, 0)),
                        original.getCompoundOrEmpty(entry.getIntOr("state", 0)));
            }
        }
        var palette = new ListTag();
        var indices = new LinkedHashMap<CompoundTag, Integer>();
        for (var value : blocks) {
            if (!(value instanceof CompoundTag entry)) continue;
            int oldIndex = entry.getIntOr("state", 0);
            var old = original.getCompoundOrEmpty(oldIndex);
            var nbt = entry.contains("nbt") ? entry.getCompoundOrEmpty("nbt") : null;
            CompoundTag current = converted[oldIndex];
            if (current == null) {
                current = modern(old, nbt);
                if (old.getStringOr("Name", "").equals("minecraft:wooden_door")) {
                    var pos = entry.getListOrEmpty("pos");
                    var props = current.getCompoundOrEmpty("Properties");
                    boolean upper = props.getStringOr("half", "").equals("upper");
                    var pair = doors.get(List.of(pos.getIntOr(0, 0), pos.getIntOr(1, 0) + (upper ? -1 : 1), pos.getIntOr(2, 0)));
                    if (pair == null) throw new IllegalArgumentException("Unpaired door at " + pos);
                    var other = pair.getCompoundOrEmpty("Properties");
                    for (String prop : upper ? List.of("facing", "open") : List.of("hinge", "powered"))
                        props.putString(prop, other.getStringOr(prop, ""));
                    current.put("Properties", props);
                }
            }
            if (nbt != null) updateTile(entry, nbt, current.getStringOr("Name", ""));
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
        String name = original.getStringOr("Name", "");
        var p = original.getCompoundOrEmpty("Properties").copy();
        if (name.startsWith(PREFIX)) {
            String id = name.substring(PREFIX.length());
            String type = p.getStringOr("type", "");
            p.remove("type");
            id = switch (id) {
                case "stone" -> type.equals("abyssalnitestone") ? "abydreadstone" : type;
                case "cobblestone" -> type + "cobblestone";
                case "ingotblock" -> type + "block";
                case "statue", "decorativestatue" -> {
                    p.putString("facing", List.of("down", "up", "north", "south", "west", "east").get(tile.getIntOr("Facing", 0)));
                    yield (id.equals("statue") ? "" : "decorative") + type + "statue";
                }
                default -> type.isEmpty() || type.equals("normal") ? id : type + "_" + id;
            };
            if (id.endsWith("slab1")) {
                p.putString("type", p.getStringOr("half", ""));
                p.remove("half");
                p.remove("variant");
            }
            if (id.endsWith("stairs") || id.endsWith("fence") || id.endsWith("slab1")) p.putString("waterlogged", "false");
            if (!BLOCKS.contains(id)) throw new IllegalArgumentException("Unknown structure block " + id);
            name = PREFIX + id;
        } else {
            switch (name) {
                case "minecraft:bed" -> name = "minecraft:" + DYES.get(tile.getIntOr("color", 0)) + "_bed";
                case "minecraft:wall_banner" -> name = "minecraft:" + DYES.get(15-tile.getIntOr("Base", 0)) + "_wall_banner";
                case "minecraft:wooden_door" -> name = "minecraft:oak_door";
                case "minecraft:stone_button", "minecraft:wooden_button" -> {
                    if (name.equals("minecraft:wooden_button")) name = "minecraft:oak_button";
                    p.putString("face", "wall");
                }
                case "minecraft:carpet", "minecraft:stained_glass_pane" -> {
                    String color = p.getStringOr("color", "");
                    p.remove("color");
                    name = "minecraft:" + (color.equals("silver") ? "light_gray" : color) + "_" + name.substring(10);
                }
                case "minecraft:torch", "minecraft:redstone_torch", "minecraft:unlit_redstone_torch" -> {
                    boolean wall = !p.getStringOr("facing", "").equals("up");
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
                    name = "minecraft:" + List.of("anvil", "chipped_anvil", "damaged_anvil").get(Integer.parseInt(p.getStringOr("damage", "0")));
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
        if (tag.getStringOr("id", "").equals("minecraft:banner")) {
            tag.remove("Base");
            for (var pattern : tag.getListOrEmpty("Patterns")) {
                if (!(pattern instanceof CompoundTag row)) continue;
                row.putInt("Color", 15-row.getIntOr("Color", 0));
            }
        }
        if (tag.getStringOr("id", "").equals("minecraft:bed")) tag.remove("color");
        for (var raw : tag.getListOrEmpty("Items")) {
            if (!(raw instanceof CompoundTag stack)) continue;
            String id = stack.getStringOr("id", "");
            int meta = stack.getIntOr("Damage", 0);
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
