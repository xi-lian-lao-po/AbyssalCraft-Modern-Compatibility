package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.nbt.*;

final class StructureData {
    record Cell(int x, int y, int z) {}
    record State(String name, Map<String, String> properties) {
        State(String name) { this(name, Map.of()); }
        static State stairs(String name, int meta) {
            return new State(name, Map.of("facing", List.of("east", "west", "south", "north").get(meta & 3),
                    "half", (meta & 4) == 0 ? "bottom" : "top", "shape", "straight", "waterlogged", "false"));
        }
        CompoundTag nbt() {
            var tag = new CompoundTag();
            tag.putString("Name", name);
            if (!properties.isEmpty()) {
                var props = new CompoundTag();
                properties.forEach(props::putString);
                tag.put("Properties", props);
            }
            return tag;
        }
    }

    private final Map<Cell, State> cells = new LinkedHashMap<>();
    void put(int x, int y, int z, State state) {
        cells.put(new Cell(x, y, z), state);
    }

    private static ListTag xyz(int x, int y, int z) {
        var xyz = new ListTag();
        xyz.add(IntTag.valueOf(x));
        xyz.add(IntTag.valueOf(y));
        xyz.add(IntTag.valueOf(z));
        return xyz;
    }

    record Template(Cell min, List<Cell> positions, CompoundTag data) {}

    // 空气也是一次明确写入。未列出的坐标不补任何方块，保留原地形。
    Template build() {
        if (cells.isEmpty()) throw new IllegalStateException("Empty structure");
        var xs = cells.keySet().stream().mapToInt(Cell::x).summaryStatistics();
        var ys = cells.keySet().stream().mapToInt(Cell::y).summaryStatistics();
        var zs = cells.keySet().stream().mapToInt(Cell::z).summaryStatistics();
        var min = new Cell(xs.getMin(), ys.getMin(), zs.getMin());
        var root = new CompoundTag();
        root.putInt("DataVersion", 3465);
        root.put("size", xyz(xs.getMax()-min.x+1, ys.getMax()-min.y+1, zs.getMax()-min.z+1));
        var index = new LinkedHashMap<State,Integer>();
        var blocks = new ListTag();
        cells.forEach((pos, state) -> {
            var entry = new CompoundTag();
            entry.put("pos", xyz(pos.x-min.x, pos.y-min.y, pos.z-min.z));
            entry.putInt("state", index.computeIfAbsent(state, key -> index.size()));
            blocks.add(entry);
        });
        var palette = new ListTag();
        for (var state : index.keySet()) palette.add(state.nbt());
        root.put("palette", palette);
        root.put("blocks", blocks);
        root.put("entities", new ListTag());
        return new Template(min, List.copyOf(cells.keySet()), root);
    }
}
