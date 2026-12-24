package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;
import static com.hp.compat.mod_abyssalcraft_modern_compat.StructureData.*;

final class SitePreview {
    private static volatile Map<String, Template> data = Map.of();
    static Template get(String key) { return data.get(key); }
    static void initialize(Map<String, byte[]> bytes) {
        data = Map.of("basic", read(bytes, "BasicStructure", 3, 3, 3, 23),
                "totempole", read(bytes, "TotemPoleStructure", 1, 4, 1, 4),
                "archway", read(bytes, "ArchwayStructure", 5, 5, 1, 18));
    }

    // 只识别旧构造器中数组元素引用的方块和枚举。空引用保留为空位，不执行构造器。
    private static Template read(Map<String, byte[]> bytes, String name, int width, int height, int depth, int expected) {
        var type = HouseReader.fields(bytes.get(name), "common/structures/pe/" + name);
        var out = new StructureData();
        int cell = 0;
        boolean array = false;
        String block = null;
        var props = new HashMap<String,String>();
        for (var insn : HouseReader.method(type, "<init>")) {
            int op = insn.getOpcode();
            if (op == ANEWARRAY) array = true;
            if (!array) continue;
            if (op == ACONST_NULL) { cell++; continue; }
            if (insn instanceof FieldInsnNode field && (op == GETFIELD || op == GETSTATIC)) {
                switch (field.name) {
                    case "stone", "monolith_stone" -> block = "monolithstone";
                    case "monolith_pillar" -> block = "monolithpillar";
                    case "statue" -> { block = "cthulhustatue"; props.put("facing", "north"); }
                    case "YOGSOTHOTH", "AZATHOTH", "NYARLATHOTEP" -> block = field.name.toLowerCase(Locale.ROOT) + "statue";
                    case "darkstone_cobblestone_wall" -> block = "dscwall";
                    case "darkstone_cobblestone_stairs" -> block = "dcstairs";
                    case "darkstone_cobblestone_slab" -> block = "darkcobbleslab1";
                    case "NORTH", "WEST", "EAST", "SOUTH" -> props.put("facing", field.name.toLowerCase(Locale.ROOT));
                    case "TOP" -> props.put("dcstairs".equals(block) ? "half" : "type", "top");
                }
            }
            if (op == AASTORE && block != null) {
                out.put(cell / depth % width, cell / (width * depth), cell % depth, new State(Catalog.PREFIX + block, Map.copyOf(props)));
                block = null;
                props.clear();
                cell++;
            }
        }
        var result = out.build();
        if (cell != width * height * depth || result.positions().size() != expected)
            throw new IllegalArgumentException("Unexpected shrine layout " + name + " " + cell + "/" + result.positions().size());
        return result;
    }
}
