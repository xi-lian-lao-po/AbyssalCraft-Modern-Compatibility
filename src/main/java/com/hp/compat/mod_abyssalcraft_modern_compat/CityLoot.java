package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

final class CityLoot {
    static final List<String> TABLES = List.of("blacksmith", "farmhouse", "house", "library", "storage_junk", "storage_treasure");
    private static final String DIRECTORY = "chests/omothol/";
    private static final List<String> FISH = List.of("cod", "salmon", "tropical_fish", "pufferfish");
    private static final List<String> DYES = List.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");
    private static final Pattern LAYER = Pattern.compile("\\{Pattern:\\s*\"([a-z]+)\",\\s*Color:\\s*(\\d+)\\}");
    private static final Pattern BASE_COLOR = Pattern.compile("Base:\\s*(\\d+)");
    private static final Pattern REPAIR_COST = Pattern.compile("RepairCost:\\s*(\\d+)");
    private static final Pattern DISPLAY_NAME = Pattern.compile("display:\\s*\\{Name:\\s*\"([^\"]+)\"\\}");

    static String path(String name) { return "loot_tables/" + DIRECTORY + name + ".json"; }
    static String modernPath(String name) { return "loot_table/" + DIRECTORY + name + ".json"; }
    static String key(String name) { return Catalog.PREFIX + DIRECTORY + name; }

    static byte[] convert(JsonObject root) {
        root.addProperty("type", "minecraft:chest");
        for (var value : root.getAsJsonArray("pools")) {
            var pool = value.getAsJsonObject();
            uniform(pool, "rolls");
            for (var raw : pool.getAsJsonArray("entries")) convertEntry(raw.getAsJsonObject());
        }
        return encode(root);
    }

    private static void uniform(JsonObject parent, String name) {
        if (parent.get(name).isJsonObject()) parent.getAsJsonObject(name).addProperty("type", "minecraft:uniform");
    }

    private static void convertEntry(JsonObject entry) {
        String old = entry.get("name").getAsString();
        entry.addProperty("type", "minecraft:item");
        int min = 0, max = 0;
        if (entry.has("functions")) {
            var iter = entry.getAsJsonArray("functions").iterator();
            while (iter.hasNext()) {
                var op = iter.next().getAsJsonObject();
                switch (op.get("function").getAsString()) {
                    case "set_data" -> {
                        var data = op.get("data");
                        min = data.isJsonObject() ? data.getAsJsonObject().get("min").getAsInt() : data.getAsInt();
                        max = data.isJsonObject() ? data.getAsJsonObject().get("max").getAsInt() : min;
                        if (min == max) iter.remove();
                        else {
                            var variants = new JsonArray();
                            for (int meta = min; meta <= max; meta++) variants.add(item(old, meta));
                            op.remove("data");
                            op.addProperty("function", Catalog.PREFIX + "select_variant");
                            op.add("variants", variants);
                        }
                    }
                    case "set_damage" -> {
                        op.addProperty("function", "minecraft:set_damage");
                        uniform(op, "damage");
                    }
                    case "set_count" -> {
                        op.addProperty("function", "minecraft:set_count");
                        uniform(op, "count");
                    }
                    case "set_nbt" -> {
                        // 1.21.1 移除 set_nbt，将旗帜/盾牌图案、底色、名称与铁砧惩罚转换为 set_components。
                        String rawTag = op.remove("tag").getAsString();
                        var components = new JsonObject();
                        var patterns = new JsonArray();
                        var matcher = LAYER.matcher(rawTag);
                        while (matcher.find()) {
                            var layer = new JsonObject();
                            layer.addProperty("pattern", bannerPattern(matcher.group(1)));
                            layer.addProperty("color", DYES.get(15 - Integer.parseInt(matcher.group(2))));
                            patterns.add(layer);
                        }
                        if (!patterns.isEmpty()) components.add("minecraft:banner_patterns", patterns);
                        var baseMatch = BASE_COLOR.matcher(rawTag);
                        if (baseMatch.find())
                            components.addProperty("minecraft:base_color", DYES.get(15 - Integer.parseInt(baseMatch.group(1))));
                        var repairMatch = REPAIR_COST.matcher(rawTag);
                        if (repairMatch.find())
                            components.addProperty("minecraft:repair_cost", Integer.parseInt(repairMatch.group(1)));
                        var nameMatch = DISPLAY_NAME.matcher(rawTag);
                        if (nameMatch.find())
                            components.addProperty("minecraft:custom_name", "\"" + nameMatch.group(1) + "\"");
                        op.addProperty("function", "minecraft:set_components");
                        op.add("components", components);
                    }
                    case "minecraft:enchant_randomly" -> {
                        if (op.has("enchantments")) op.add("options", op.remove("enchantments"));
                    }
                    default -> throw new IllegalArgumentException("Unknown city loot function " + op);
                }
            }
            if (entry.getAsJsonArray("functions").isEmpty()) entry.remove("functions");
        }
        entry.addProperty("name", item(old, min));
    }

    private static String bannerPattern(String code) {
        return switch (code) {
            case "flo" -> "minecraft:flower";
            case "ts" -> "minecraft:stripe_top";
            case "bs" -> "minecraft:stripe_bottom";
            default -> throw new IllegalArgumentException("Unknown legacy banner pattern: " + code);
        };
    }

    private static String item(String old, int meta) {
        if (old.startsWith(Catalog.PREFIX)) {
            var name = old.substring(Catalog.PREFIX.length());
            String id = Catalog.LEGACY.getOrDefault(name + "/" + meta, name);
            if (!Catalog.ITEMS.contains(id)) throw new IllegalArgumentException("Missing city loot " + old + "/" + meta);
            return Catalog.PREFIX + id;
        }
        return switch (old) {
            case "minecraft:dye" -> switch (meta) {
                case 0 -> "minecraft:ink_sac";
                case 12 -> "minecraft:light_blue_dye";
                case 15 -> "minecraft:bone_meal";
                default -> throw new IllegalArgumentException("Unexpected dye " + meta);
            };
            case "minecraft:golden_rail" -> "minecraft:powered_rail";
            case "minecraft:fish" -> "minecraft:" + FISH.get(meta);
            case "minecraft:banner" -> meta == 0 ? "minecraft:black_banner" : "minecraft:light_blue_banner";
            default -> old;
        };
    }

    private static byte[] encode(JsonObject json) {
        return json.toString().getBytes(StandardCharsets.UTF_8);
    }
}
