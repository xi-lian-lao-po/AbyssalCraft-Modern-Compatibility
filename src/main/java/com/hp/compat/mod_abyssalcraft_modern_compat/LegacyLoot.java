package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;

final class LegacyLoot {
    static byte[] squid(JsonObject loot) {
        var entry = loot.getAsJsonArray("pools").get(0).getAsJsonObject().getAsJsonArray("entries").get(0).getAsJsonObject();
        var functions = entry.getAsJsonArray("functions");
        var data = functions.get(1).getAsJsonObject();
        if (!entry.get("name").getAsString().equals("minecraft:dye") || !data.get("function").getAsString().equals("set_data")
                || data.get("data").getAsInt() != 0) throw new IllegalArgumentException("Unknown squid drop");
        functions.remove(1);
        entry.addProperty("name", "minecraft:ink_sac");
        return entity(loot);
    }

    static byte[] entity(JsonObject loot) {
        loot.addProperty("type", "minecraft:entity");
        for (var raw : loot.getAsJsonArray("pools")) {
            var pool = raw.getAsJsonObject();
            if (pool.has("conditions")) for (var value : pool.getAsJsonArray("conditions"))
                convertCondition(value.getAsJsonObject());
            for (var value : pool.getAsJsonArray("entries")) {
                var entry = value.getAsJsonObject();
                qualify(entry, "type");
                if (entry.has("conditions")) for (var cond : entry.getAsJsonArray("conditions"))
                    convertCondition(cond.getAsJsonObject());
                if (entry.has("name") && entry.get("name").getAsString().equals("minecraft:wool")) {
                    var operations = entry.getAsJsonArray("functions");
                    var data = operations.get(0).getAsJsonObject();
                    if (operations.size() != 1 || !data.get("function").getAsString().equals("minecraft:set_data")
                            || data.get("data").getAsInt() != 0) throw new IllegalArgumentException("Unexpected sheep wool metadata");
                    entry.remove("functions");
                    entry.addProperty("name", "minecraft:white_wool");
                }
                if (entry.has("name") && entry.get("name").getAsString().equals("abyssalcraft:shoggothflesh")) {
                    var operations = entry.getAsJsonArray("functions");
                    var op = operations.get(operations.size() - 1).getAsJsonObject();
                    if (!op.get("function").getAsString().equals("set_data")) throw new IllegalArgumentException("Unknown flesh metadata");
                    String mapped = Catalog.LEGACY.get("shoggothflesh/" + op.get("data").getAsInt());
                    entry.addProperty("name", Catalog.PREFIX + java.util.Objects.requireNonNull(mapped));
                    operations.remove(operations.size() - 1);
                }
                if (!entry.has("functions")) continue;
                for (var function : entry.getAsJsonArray("functions")) {
                    var op = function.getAsJsonObject();
                    qualify(op, "function");
                    // 1.21.1 移除 looting_enchant，迁移为 enchanted_count_increase。
                    if (op.get("function").getAsString().equals("minecraft:looting_enchant")) {
                        op.addProperty("function", "minecraft:enchanted_count_increase");
                        op.addProperty("enchantment", "minecraft:looting");
                    }
                    if (op.has("count") && op.get("count").isJsonObject())
                        op.getAsJsonObject("count").addProperty("type", "minecraft:uniform");
                }
            }
        }
        return loot.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void convertCondition(JsonObject cond) {
        qualify(cond, "condition");
        // 1.21.1 移除 random_chance_with_looting，迁移为 random_chance_with_enchanted_bonus。
        if (cond.get("condition").getAsString().equals("minecraft:random_chance_with_looting")) {
            float base = cond.remove("chance").getAsFloat();
            float mult = cond.remove("looting_multiplier").getAsFloat();
            cond.addProperty("condition", "minecraft:random_chance_with_enchanted_bonus");
            cond.addProperty("enchantment", "minecraft:looting");
            cond.addProperty("unenchanted_chance", base);
            var linear = new JsonObject();
            linear.addProperty("type", "minecraft:linear");
            linear.addProperty("base", base + mult);
            linear.addProperty("per_level_above_first", mult);
            cond.add("enchanted_chance", linear);
        }
    }

    private static void qualify(JsonObject value, String key) {
        String id = value.get(key).getAsString();
        if (!id.contains(":")) value.addProperty(key, "minecraft:" + id);
    }
}
