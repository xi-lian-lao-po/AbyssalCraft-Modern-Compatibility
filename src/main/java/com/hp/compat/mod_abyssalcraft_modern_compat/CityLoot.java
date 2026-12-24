package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

final class CityLoot {
    static final List<String> TABLES = List.of("blacksmith", "farmhouse", "house", "library", "storage_junk", "storage_treasure");
    private static final String DIRECTORY = "chests/omothol/";
    private static final Pattern COLOR = Pattern.compile("(Color|Base):\\s*(\\d+)");
    private static final List<String> FISH = List.of("cod", "salmon", "tropical_fish", "pufferfish");

    static String path(String name) { return "loot_tables/" + DIRECTORY + name + ".json"; }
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
                        op.addProperty("function", "minecraft:set_nbt");
                        String tag = COLOR.matcher(op.get("tag").getAsString()).replaceAll(match ->
                                match.group(1) + ": " + (15 - Integer.parseInt(match.group(2))));
                        op.addProperty("tag", tag.replace("Name: \"Abyssalshield\"", "Name: '\"Abyssalshield\"'"));
                    }
                    case "minecraft:enchant_randomly" -> {}
                    default -> throw new IllegalArgumentException("Unknown city loot function " + op);
                }
            }
            if (entry.getAsJsonArray("functions").isEmpty()) entry.remove("functions");
        }
        entry.addProperty("name", item(old, min));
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
