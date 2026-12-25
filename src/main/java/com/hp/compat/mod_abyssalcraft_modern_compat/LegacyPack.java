package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.hp.compat.mod_abyssalcraft_modern_compat.Catalog.*;

final class LegacyPack {
    private static final List<String> CREATURES = List.of("shadowcreature", "shadowmonster", "shadowbeast",
            "omotholghoul", "depthsghoul", "gskeleton", "coraliumsquid", "shadowboss", "dreadguard",
            "chagarothfist", "chagarothspawn", "dreadspawn", "greaterdreadspawn", "lesserdreadbeast",
            "chagaroth", "abygolem", "dreadgolem", "dreadling",
            "evilpig", "evilcow", "evilchicken", "evilsheep", "demonpig", "demoncow", "antibat", "antichicken", "anticow", "antipig",
            "shuboffspring",
            "lessershoggoth",
            "dragonminion",
            "dragonboss",
            "jzahar",
            "antiplayer", "antiskeleton",
            "antispider", "anticreeper",
            "antizombie", "antiabyssalzombie", "antighoul",
            "demonchicken", "demonsheep");
    private static final Map<String, String> MOB_LOOT = Map.ofEntries(
            Map.entry("chagarothspawn", "spawn_of_chagaroth"),
            Map.entry("dreadguard", "dreadguard"),
            Map.entry("dreadspawn", "dread_spawn"),
            Map.entry("greaterdreadspawn", "greater_dread_spawn"),
            Map.entry("lesserdreadbeast", "lesser_dreadbeast"),
            Map.entry("gskeleton", "skeleton_goliath"),
            Map.entry("omotholghoul", "omothol_ghoul"),
            Map.entry("jzaharminion", "minion_of_the_gatekeeper"),
            Map.entry("abygolem", "abyssalnite_golem"),
            Map.entry("dreadgolem", "dreaded_abyssalnite_golem"),
            Map.entry("dreadling", "dreadling"),
            Map.entry("evilpig", "evil_pig"),
            Map.entry("evilcow", "evil_cow"),
            Map.entry("evilchicken", "evil_chicken"),
            Map.entry("evilsheep", "evil_sheep"),
            Map.entry("demonpig", "demon_pig"),
            Map.entry("demoncow", "demon_cow"),
            Map.entry("demonchicken", "demon_chicken"),
            Map.entry("antichicken", "anti_chicken"),
            Map.entry("anticow", "anti_cow"),
            Map.entry("antipig", "anti_pig"),
            Map.entry("antiskeleton", "anti_skeleton"),
            Map.entry("antispider", "anti_spider"),
            Map.entry("anticreeper", "anti_creeper"),
            Map.entry("antizombie", "anti_zombie"),
            Map.entry("antiabyssalzombie", "abyssal_anti_zombie"),
            Map.entry("antighoul", "anti_ghoul"),
            Map.entry("lessershoggoth", "lesser_shoggoth"),
            Map.entry("lesser_abyssal_shoggoth", "lesser_abyssal_shoggoth"),
            Map.entry("lesser_dreaded_shoggoth", "lesser_dreaded_shoggoth"),
            Map.entry("lesser_omothol_shoggoth", "lesser_omothol_shoggoth"),
            Map.entry("lesser_shadow_shoggoth", "lesser_shadow_shoggoth"),
            Map.entry("dragonminion", "spectral_dragon"),
            Map.entry("demonsheep", "demon_sheep"));
    private static final Map<String, String> OPTIONS = new HashMap<>();
    static {
        for (String row : lines("gates")) {
            String[] pair = row.split(" ");
            OPTIONS.put(pair[0], pair[1]);
        }
    }
    private static JsonObject parse(byte[] bytes) {
        return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
    }
    private static byte[] encode(JsonObject data) {
        return data.toString().getBytes(StandardCharsets.UTF_8);
    }
    private static final List<String> ADVANCEMENTS = List.of(
            "advancements/dreadium.json",
            "advancements/ethaxium.json",
            "advancements/mine_abyssal_coralium.json",
            "advancements/mine_abyssal_ores.json",
            "advancements/mine_abyssalnite.json",
            "advancements/mine_coralium.json",
            "advancements/mine_dreadlands_ores.json",
            "advancements/root.json",
            "advancements/shadow_gems.json");

    static Set<String> paths(boolean client) {
        var paths = new HashSet<String>(ADVANCEMENTS);
        for (String id : RECIPES) paths.add("recipes/" + id + ".json");
        for (String name : MOB_LOOT.values()) paths.add("loot_tables/entities/" + name + ".json");
        paths.add("loot_tables/entities/abyssal_zombie.json");
        paths.add("loot_tables/chests/mineshaft.json");
        paths.add("loot_tables/chests/stronghold_corridor.json");
        paths.add("loot_tables/chests/stronghold_crossing.json");
        for (String name : CityLoot.TABLES) paths.add(CityLoot.path(name));
        for (String name : RemnantData.NAMES) paths.add("loot_tables/entities/" + name + ".json");
        for (String name : List.of("creature", "monster", "beast")) paths.add("loot_tables/entities/shadow_" + name + ".json");
        for (String name : GHOUL_VARIANTS) paths.add("loot_tables/entities/" + name + ".json");
        paths.add("loot_tables/entities/coralium_infested_squid.json");
        if (client) paths.addAll(lines("client"));
        return Set.copyOf(paths);
    }

    static Map<String, Map<String, byte[]>> server(Map<String, byte[]> input) {
        var output = new HashMap<String, byte[]>();
        for (String path : ADVANCEMENTS) {
            var advancement = parse(input.get(path));
            var display = advancement.getAsJsonObject("display");
            if (display.has("background")) display.addProperty("background", modern(display.get("background").getAsString()));
            if (display.has("icon")) {
                var icon = display.getAsJsonObject("icon");
                if (icon.has("item")) icon.add("id", icon.remove("item"));
            }
            for (var criterion : advancement.getAsJsonObject("criteria").entrySet()) {
                var conditions = criterion.getValue().getAsJsonObject().getAsJsonObject("conditions");
                for (var predicate : conditions.getAsJsonArray("items")) {
                    var item = predicate.getAsJsonObject();
                    var alternatives = new JsonArray();
                    alternatives.add(item.remove("item"));
                    item.add("items", alternatives);
                }
            }
            output.put("advancement/" + path.substring("advancements/".length()), encode(advancement));
        }
        for (String id : RECIPES) {
            String path = "recipes/" + id + ".json";
            var recipe = parse(input.get(path));
            String type = recipe.get("type").getAsString();
            if (type.startsWith("forge:ore_")) recipe.addProperty("type", type.replace("forge:ore_", "minecraft:crafting_"));
            if (recipe.has("ingredients")) recipe.add("ingredients", convertIngredients(recipe.get("ingredients")));
            if (recipe.has("key")) {
                var keys = new JsonObject();
                recipe.getAsJsonObject("key").entrySet().forEach(key -> keys.add(key.getKey(), convertIngredient(key.getValue())));
                recipe.add("key", keys);
            }
            if (id.equals("spawn_egg")) {
                var outputEgg = recipe.getAsJsonObject("result");
                if (!outputEgg.get("nbt").getAsString().contains("abyssalcraft:shadowboss"))
                    throw new IllegalArgumentException("Unexpected boss egg");
                outputEgg.remove("nbt");
                outputEgg.remove("type");
                outputEgg.remove("item");
                outputEgg.addProperty("id", PREFIX + "shadowboss_spawn_egg");
            } else {
                convertResult(recipe.getAsJsonObject("result"));
            }
            if (id.startsWith("crystalbag_") && !id.equals("crystalbag_small"))
                recipe.addProperty("type", PREFIX + "bag_upgrade");
            if (id.startsWith("necronomicon_") || id.equals("abyssalnomicon"))
                recipe.addProperty("type", PREFIX + "tome_upgrade");
            if (OPTIONS.containsKey(id)) {
                var condition = new JsonObject();
                condition.addProperty("type", PREFIX + "module");
                condition.addProperty("option", OPTIONS.get(id));
                var conditions = new JsonArray();
                conditions.add(condition);
                recipe.add("neoforge:conditions", conditions);
            }
            output.put("recipe/" + id + ".json", encode(recipe));
        }
        MOB_LOOT.forEach((mob, source) -> output.put("loot_table/entities/" + mob + ".json",
                LegacyLoot.entity(parse(input.get("loot_tables/entities/" + source + ".json")))));
        String zombieLoot = "loot_tables/entities/abyssal_zombie.json";
        output.put("loot_table/entities/abyssalzombie.json", LegacyLoot.entity(parse(input.get(zombieLoot))));
        for (String chest : List.of("mineshaft", "stronghold_corridor", "stronghold_crossing")) {
            String path = "loot_tables/chests/" + chest + ".json";
            output.put("loot_table/chests/" + chest + ".json", CityLoot.convert(parse(input.get(path))));
        }
        for (String name : CityLoot.TABLES) {
            String path = CityLoot.path(name);
            output.put(CityLoot.modernPath(name), CityLoot.convert(parse(input.get(path))));
        }
        for (String name : RemnantData.NAMES) {
            String path = "loot_tables/entities/" + name + ".json";
            output.put("loot_table/entities/" + name + ".json", LegacyLoot.entity(parse(input.get(path))));
        }
        for (String name : GHOUL_VARIANTS) {
            String path = "loot_tables/entities/" + name + ".json";
            output.put("loot_table/entities/" + name + ".json", LegacyLoot.entity(parse(input.get(path))));
        }
        output.put("loot_table/entities/coraliumsquid.json",
                LegacyLoot.squid(parse(input.get("loot_tables/entities/coralium_infested_squid.json"))));
        for (String name : List.of("creature", "monster", "beast"))
            output.put("loot_table/entities/shadow" + name + ".json",
                    LegacyLoot.entity(parse(input.get("loot_tables/entities/shadow_" + name + ".json"))));
        return Map.of(NS, Map.copyOf(output));
    }

    // 将 1.11 食材对象转换为 26.1.2 紧凑字符串或标签格式，水瓶解药配方保留 neoforge:components。
    private static JsonElement convertIngredients(JsonElement node) {
        if (!node.isJsonArray()) return convertIngredient(node);
        var result = new JsonArray();
        for (var child : node.getAsJsonArray()) result.add(convertIngredient(child));
        return result;
    }

    private static JsonElement convertIngredient(JsonElement node) {
        if (node.isJsonArray()) {
            var alternatives = new JsonArray();
            for (var child : node.getAsJsonArray()) alternatives.add(convertIngredient(child));
            return alternatives;
        }
        var item = node.getAsJsonObject();
        String raw = item.get("item").getAsString();
        if (item.has("type") && item.get("type").getAsString().equals("minecraft:item_nbt")) {
            String nbt = item.remove("nbt").getAsString();
            if (!raw.equals("minecraft:potion") || !nbt.contains("minecraft:water"))
                throw new IllegalArgumentException("Unsupported legacy item_nbt ingredient: " + raw + " " + nbt);
            var component = new JsonObject();
            component.addProperty("neoforge:ingredient_type", "neoforge:components");
            component.addProperty("items", "minecraft:potion");
            var components = new JsonObject();
            var potion = new JsonObject();
            potion.addProperty("potion", "minecraft:water");
            components.add("minecraft:potion_contents", potion);
            component.add("components", components);
            return component;
        }
        int meta = item.has("data") ? item.remove("data").getAsInt() : 0;
        if (raw.equals("#PLANKWOOD")) return new JsonPrimitive("#minecraft:planks");
        if (raw.startsWith("#")) {
            String tag = switch (raw) {
                case "#CHESTWOOD" -> "chests/wooden";
                case "#DYECYAN", "#DYEYELLOW", "#DYEGRAY", "#DYEPURPLE", "#DYEBLUE", "#DYEORANGE", "#DYEBLACK" ->
                        "dyes/" + raw.substring(4).toLowerCase(Locale.ROOT);
                case "#INGOTIRON" -> "ingots/iron";
                case "#INGOTCOPPER" -> "ingots/copper";
                case "#INGOTTIN" -> "ingots/tin";
                case "#STICKWOOD" -> "rods/wooden";
                case "#DUSTSULFUR" -> "dusts/sulfur";
                case "#DUSTSALTPETER" -> "dusts/saltpeter";
                default -> throw new IllegalArgumentException("Unmapped dictionary key " + raw);
            };
            return new JsonPrimitive("#c:" + tag);
        }
        return new JsonPrimitive(mapRecipeItem(raw, meta));
    }

    private static void convertResult(JsonObject result) {
        String raw = result.get("item").getAsString();
        int meta = result.has("data") ? result.remove("data").getAsInt() : 0;
        result.remove("item");
        result.addProperty("id", mapRecipeItem(raw, meta));
    }

    private static String mapRecipeItem(String raw, int meta) {
        if (raw.startsWith(PREFIX)) {
            String old = raw.substring(PREFIX.length());
            String mapped = LEGACY.get(old + "/" + meta);
            if (mapped == null && (meta != 0 && meta != 32767 || !ITEMS.contains(old)))
                throw new IllegalArgumentException("Unknown recipe variant " + raw + "/" + meta);
            return PREFIX + (mapped == null ? old : mapped);
        }
        if (raw.equals("minecraft:coal") && meta == 1) return "minecraft:charcoal";
        if (raw.equals("minecraft:stone_slab") && meta == 0) return "minecraft:smooth_stone_slab";
        if (raw.equals("minecraft:bow") && meta == 32767) return raw;
        if (raw.equals("minecraft:cooked_fish") && meta == 0) return "minecraft:cooked_cod";
        if (raw.equals("minecraft:web") && meta == 0) return "minecraft:cobweb";
        if (raw.equals("minecraft:wool") && meta == 0) return "minecraft:white_wool";
        if (!raw.startsWith("minecraft:") || meta != 0)
            throw new IllegalArgumentException("Unknown recipe input " + raw + "/" + meta);
        return raw;
    }

    static int[] colors(Map<String, byte[]> input) {
        var colors = parse(input.get("clientvars.json")).getAsJsonArray("crystalColors");
        if (colors.size() != lines("elements").size()) throw new IllegalArgumentException("Invalid crystal palette");
        int[] result = new int[colors.size()];
        for (int i = 0; i < result.length; i++) result[i] = Integer.decode(colors.get(i).getAsString());
        return result;
    }

    private static byte[] weaponModel(byte[] source, String name, String particle) {
        var root = parse(source);
        var model = new JsonObject();
        model.addProperty("loader", "neoforge:obj");
        model.addProperty("model", PREFIX + "models/item/" + name + ".obj");
        model.addProperty("flip_v", root.getAsJsonObject("defaults").getAsJsonObject("custom").get("flip-v").getAsBoolean());
        var textures = new JsonObject();
        String texture = PREFIX + "model/" + particle;
        textures.addProperty("particle", texture);
        textures.addProperty(texture, texture);
        model.add("textures", textures);
        var transforms = root.getAsJsonObject("variants").getAsJsonArray("inventory").get(0)
                .getAsJsonObject().getAsJsonObject("transform");
        var display = new JsonObject();
        for (var pair : transforms.entrySet()) {
            var current = pair.getValue().getAsJsonObject();
            var view = new JsonObject();
            var rotation = new JsonArray();
            var offset = new JsonArray();
            var scale = new JsonArray();
            int index = 0;
            for (String axis : List.of("x", "y", "z")) {
                rotation.add(current.getAsJsonArray("rotation").get(index).getAsJsonObject().get(axis));
                offset.add(16 * current.getAsJsonArray("translation").get(index).getAsFloat());
                scale.add(current.get("scale").getAsFloat());
                index++;
            }
            view.add("rotation", rotation);
            view.add("translation", offset);
            view.add("scale", scale);
            display.add(pair.getKey(), view);
        }
        model.add("display", display);
        return encode(model);
    }

    private static String modern(String path) {
        if (path.startsWith("textures/model/") || path.contains(":model/")) return path;
        return path.replace("items/", "item/").replace("blocks/", "block/");
    }

    static Map<String, Map<String, byte[]>> client(Map<String, byte[]> input) {
        Map<String, byte[]> files = new HashMap<>();
        var oldSounds = parse(input.get("sounds.json"));
        var sounds = new JsonObject();
        var soundNames = new ArrayList<>(List.of("abyssalzombie.idle", "abyssalzombie.hit", "abyssalzombie.death"));
        soundNames.addAll(RemnantData.SOUNDS);
        soundNames.addAll(List.of("chant.cthulhu", "chant.yog_sothoth_1", "chant.yog_sothoth_2", "chant.hastur_1", "chant.hastur_2", "chant.sleeping", "chant.cthugha"));
        soundNames.addAll(List.of("ghoul.pete.idle", "ghoul.wilson.idle", "ghoul.orange.idle"));
        soundNames.addAll(List.of("shoggoth.idle", "shoggoth.hit", "shoggoth.death", "shoggoth.step", "shoggoth.shoot", "shoggoth.consume", "shoggoth.birth"));
        soundNames.addAll(List.of("jzahar.charge", "jzahar.blast", "jzahar.shout", "jzahar.earthquake", "jzahar.implosion", "jzahar.black_hole"));
        soundNames.add("antiplayer.hurt");
        soundNames.addAll(List.of("golem.idle", "golem.hit", "golem.death"));
        soundNames.addAll(List.of("dreadspawn.idle", "dreadspawn.hit", "dreadspawn.death"));
        soundNames.addAll(List.of("dreadguard.idle", "dreadguard.hit", "dreadguard.death", "dreadguard.barf"));
        soundNames.addAll(List.of("sacthoth.death", "shadow.hit", "ghoul.normal.idle", "ghoul.hit", "ghoul.death"));
        for (String name : soundNames) {
            var entry = oldSounds.getAsJsonObject(name);
            entry.remove("category");
            sounds.add(name, entry);
            for (var sound : entry.getAsJsonArray("sounds")) {
                if (!sound.getAsString().startsWith(PREFIX)) continue;
                String key = "sounds/" + sound.getAsString().substring(PREFIX.length()) + ".ogg";
                files.put(key, Objects.requireNonNull(input.get(key), key));
            }
        }
        files.put("sounds.json", encode(sounds));
        // 26.1.2 移除了通用刷怪蛋模板，使用双层灰度蒙版与常量颜色生成全部刷怪蛋模型与物品定义。
        emitSpawnEggs(files);
        int cleanedEyeTextures = 0;
        int cleanedEyePixels = 0;
        for (var entry : input.entrySet()) {
            String path = entry.getKey();
            if (path.equals("textures/particles/blueflame.png")) files.put("textures/particle/blueflame.png", entry.getValue());
            else if (path.startsWith("textures/")) {
                byte[] texture = entry.getValue();
                if (path.startsWith("textures/model/") && path.endsWith("_eyes.png")) {
                    int[] stats = new int[1];
                    texture = clearTransparentRgb(texture, stats);
                    if (stats[0] > 0) {
                        cleanedEyeTextures++;
                        cleanedEyePixels += stats[0];
                    }
                }
                files.put(modern(path).replace("boss/j'zahar.png", "boss/jzahar.png"), texture);
                if (path.equals("textures/items/curse_glint.png")) files.put("textures/block/curse_glint.png", texture);
            }
            if (path.endsWith(".obj") || path.endsWith(".mtl")) {
                files.put(path, entry.getValue());
            } else if (path.startsWith("models/")) {
                var model = parse(entry.getValue());
                if (path.startsWith("models/block/ritualaltar") || path.startsWith("models/block/ritualpedestal"))
                    model.addProperty("render_type", "minecraft:cutout");
                if (path.equals("models/item/fire.json"))
                    model.getAsJsonObject("textures").addProperty("layer0", "minecraft:block/fire_0");
                if (path.equals("models/block/coraliumfire.json") || path.equals("models/block/dreadfire.json")
                        || path.equals("models/block/omotholfire.json")) model.addProperty("render_type", "minecraft:cutout");
                if (path.equals("models/item/abyssalsandglass.json"))
                    model.addProperty("render_type", "minecraft:translucent");
                if (path.equals("models/block/dltleaves.json") || path.equals("models/block/dreadleaves.json"))
                    model.addProperty("render_type", "minecraft:cutout_mipped");
                if (path.equals("models/block/dltsapling.json") || path.equals("models/block/dreadsapling.json")
                        || path.equals("models/block/dltlog_bark_2.json")) model.addProperty("render_type", "minecraft:cutout");
                if (model.has("parent") && model.get("parent").getAsString().equals("block/grass"))
                    model.addProperty("parent", "minecraft:block/cube_bottom_top");
                if (path.equals("models/block/energydepositioner.json") || path.equals("models/block/statetransformer.json") || path.equals("models/block/stonetablet.json"))
                    model.addProperty("render_type", "minecraft:cutout");
                if (model.has("elements")) {
                    for (var elem : model.getAsJsonArray("elements")) {
                        var obj = elem.getAsJsonObject();
                        if (!obj.has("faces")) continue;
                        var faces = obj.getAsJsonObject("faces");
                        faces.entrySet().removeIf(f -> {
                            var face = f.getValue().getAsJsonObject();
                            return face.has("texture") && face.get("texture").getAsString().equals("#-1");
                        });
                    }
                }
                if (model.has("textures")) {
                    var textures = model.getAsJsonObject("textures");
                    for (var tex : textures.entrySet()) tex.setValue(new JsonPrimitive(modern(tex.getValue().getAsString())));
                    if (path.equals("models/item/stonetablet_cursed.json") && textures.has("1"))
                        textures.addProperty("1", PREFIX + "block/curse_glint");
                    if (model.has("elements") && !textures.has("particle") && textures.has("0"))
                        textures.addProperty("particle", textures.get("0").getAsString());
                }
                files.put(path, encode(model));
            }
        }
        files.put("models/item/dreadkatana.json", weaponModel(input.get("blockstates/dreadkatana.json"), "dreadkatana", "katana"));
        files.put("models/item/staff.json", weaponModel(input.get("blockstates/staff.json"), "staff", "staff"));
        files.put("models/item/staff2.json", weaponModel(input.get("blockstates/staff2.json"), "staff2", "staff2"));
        files.put("models/item/cudgel.json", weaponModel(input.get("blockstates/cudgel.json"), "cudgel", "cudgel"));
        int[] crystalColors = colors(input);
        for (String id : ITEMS) {
            if (id.equals("cwater") || id.equals("antiwater")) {
                var model = new JsonObject();
                var textures = new JsonObject();
                textures.addProperty("particle", PREFIX + "block/" + (id.equals("cwater") ? "cwater" : "anti") + "_still");
                model.add("textures", textures);
                files.put("models/block/" + id + ".json", encode(model));
                var normal = new JsonObject();
                normal.addProperty("model", PREFIX + "block/" + id);
                var variants = new JsonObject();
                variants.add("", normal);
                var state = new JsonObject();
                state.add("variants", variants);
                files.put("blockstates/" + id + ".json", encode(state));
                emitFluidBucketItem(files, id, PREFIX + (id.equals("cwater") ? "liquidcoralium" : "liquidantimatter"));
                continue;
            }
            if (id.equals("ritualaltar") || id.equals("ritualpedestal")) {
                var variants = new JsonObject();
                for (int material = 0; material < RITUAL_STONES.size(); material++) {
                    var ref = new JsonObject();
                    ref.addProperty("model", PREFIX + "block/" + id + "_" + material);
                    variants.add("material=" + RITUAL_STONES.get(material), ref);
                }
                var state = new JsonObject();
                state.add("variants", variants);
                files.put("blockstates/" + id + ".json", encode(state));
                var icon = new JsonObject();
                icon.addProperty("parent", PREFIX + "block/" + id + "_0");
                files.put("models/item/" + id + ".json", encode(icon));
                emitSimpleItem(files, id, null);
                continue;
            }
            if (id.equals("fire")) {
                var fire = parse(input.get("blockstates/fire.json"));
                for (var part : fire.getAsJsonArray("multipart"))
                    for (var raw : part.getAsJsonObject().getAsJsonArray("apply")) {
                        var model = raw.getAsJsonObject();
                        model.addProperty("model", "minecraft:block/" + model.get("model").getAsString());
                    }
                files.put("blockstates/fire.json", encode(fire));
                continue;
            }
            if (GatewayRoute.PORTALS.contains(id)) {
                var state = new JsonObject();
                var variants = new JsonObject();
                for (String axis : List.of("x", "z")) {
                    String name = id + (axis.equals("x") ? "_ns" : "_ew");
                    String path = "models/block/" + name + ".json";
                    var model = parse(files.get(path));
                    model.addProperty("render_type", "minecraft:translucent");
                    files.put(path, encode(model));
                    var ref = new JsonObject();
                    ref.addProperty("model", PREFIX + "block/" + name);
                    variants.add("axis=" + axis, ref);
                }
                state.add("variants", variants);
                files.put("blockstates/" + id + ".json", encode(state));
                continue;
            }
            if (id.equals("shoggothblock")) {
                var state = new JsonObject();
                var variants = new JsonObject();
                for (int layer = 1; layer <= 8; layer++) {
                    var model = new JsonObject();
                    model.addProperty("parent", "minecraft:block/" + (layer == 8 ? "cube_all" : "snow_height" + layer * 2));
                    var texture = new JsonObject();
                    texture.addProperty(layer == 8 ? "all" : "texture", PREFIX + "block/shoggothooze");
                    texture.addProperty("particle", PREFIX + "block/shoggothooze");
                    model.add("textures", texture);
                    String name = layer == 8 ? id : id + "_" + layer;
                    files.put("models/block/" + name + ".json", encode(model));
                    var ref = new JsonObject();
                    ref.addProperty("model", PREFIX + "block/" + name);
                    variants.add("layers=" + layer, ref);
                }
                state.add("variants", variants);
                files.put("blockstates/shoggothblock.json", encode(state));
                continue;
            }
            if (POWER.containsKey(id)) {
                String path = "models/block/" + id + ".json";
                if (POWER.get(id).kind().equals("relay")) {
                    var model = parse(files.get("models/block/energyrelay.json"));
                    var icon = parse(files.get("models/item/" + id + ".json"));
                    if (icon.has("textures")) {
                        String side = icon.getAsJsonObject("textures").get("0").getAsString();
                        model.getAsJsonObject("textures").addProperty("0", side);
                        model.getAsJsonObject("textures").addProperty("particle", side);
                    }
                    model.addProperty("render_type", "minecraft:cutout");
                    files.put(path, encode(model));
                    var variants = new JsonObject();
                    var state = new JsonObject();
                    int index = 0;
                    for (String direction : List.of("north", "east", "south", "west", "down", "up")) {
                        var part = new JsonObject();
                        part.addProperty("model", PREFIX + "block/" + id);
                        if (index < 4) part.addProperty("y", 90 * index);
                        else part.addProperty("x", index == 4 ? 90 : 270);
                        variants.add("facing=" + direction, part);
                        index++;
                    }
                    state.add("variants", variants);
                    files.put("blockstates/" + id + ".json", encode(state));
                    continue;
                }
                var model = parse(files.get(path));
                model.addProperty("render_type", "minecraft:cutout");
                files.put(path, encode(model));
            }
            if (id.equals("statetransformer")) {
                var state = new JsonObject();
                var parts = new JsonArray();
                int rotation = 180;
                for (String direction : List.of("north", "east", "south", "west")) {
                    for (String name : List.of("statetransformer", "stonetablet")) {
                        var condition = new JsonObject();
                        condition.addProperty("facing", direction);
                        if (name.equals("stonetablet")) condition.addProperty("tablet", "true");
                        var model = new JsonObject();
                        model.addProperty("model", PREFIX + "block/" + name);
                        model.addProperty("y", rotation);
                        var part = new JsonObject();
                        part.add("when", condition);
                        part.add("apply", model);
                        parts.add(part);
                    }
                    rotation = (rotation + 90) % 360;
                }
                state.add("multipart", parts);
                files.put("blockstates/statetransformer.json", encode(state));
                continue;
            }
            if (id.equals("crystallizer") || id.equals("transmutator") || id.equals("materializer")) {
                var state = new JsonObject();
                var variants = new JsonObject();
                int rotation = 0;
                for (String direction : List.of("north", "east", "south", "west")) {
                    for (boolean lit : id.equals("materializer") ? List.of(false) : List.of(false, true)) {
                        var entry = new JsonObject();
                        entry.addProperty("model", PREFIX + "block/" + id + (lit ? "_on" : ""));
                        entry.addProperty("y", rotation);
                        variants.add("facing=" + direction + (id.equals("materializer") ? "" : ",lit=" + lit), entry);
                    }
                    rotation += 90;
                }
                state.add("variants", variants);
                files.put("blockstates/" + id + ".json", encode(state));
                continue;
            }
            if (id.startsWith("dreadaltar") || id.equals("odb") || id.equals("engraver") || decorativeStatue(id) || activeStatue(id)) {
                String mesh = decorativeStatue(id) ? id.substring("decorative".length()) : id;
                var model = new JsonObject();
                model.addProperty("parent", "minecraft:block/block");
                model.addProperty("loader", "neoforge:obj");
                model.addProperty("model", PREFIX + "models/block/" + mesh + ".obj");
                model.addProperty("flip_v", true);
                var textures = new JsonObject();
                String texture = PREFIX + "model/blocks/" + (id.startsWith("dreadaltar") ? "dreadaltar" : mesh);
                textures.addProperty("particle", texture);
                textures.addProperty(texture, texture);
                model.add("textures", textures);
                files.put("models/block/" + id + ".json", encode(model));
                files.put("models/item/" + id + ".json", encode(model));
                var state = new JsonObject();
                var variants = new JsonObject();
                if (id.equals("odb") || id.startsWith("dreadaltar")) {
                    var ref = new JsonObject();
                    ref.addProperty("model", PREFIX + "block/" + id);
                    variants.add("", ref);
                    state.add("variants", variants);
                    files.put("blockstates/" + id + ".json", encode(state));
                    continue;
                }
                int rotation = mesh.equals("nyarlathotepstatue") ? 90 : 0;
                for (String direction : List.of("north", "east", "south", "west")) {
                    var entry = new JsonObject();
                    entry.addProperty("model", PREFIX + "block/" + id);
                    entry.addProperty("y", rotation);
                    variants.add("facing=" + direction, entry);
                    rotation = (rotation + 90) % 360;
                }
                state.add("variants", variants);
                files.put("blockstates/" + id + ".json", encode(state));
                continue;
            }
            if (BUILDINGS.containsKey(id)) {
                BuildingPack.emit(files, id, BUILDINGS.get(id));
                continue;
            }
            var crystal = CRYSTALS.get(id);
            String base = crystal == null ? id : crystal.kind();
            if (id.contains("charm_") && !id.startsWith("ritualcharm_")) base = id.substring(0, id.lastIndexOf('_'));
            String itemPath = "models/item/" + base + ".json";
            byte[] item = Objects.requireNonNull(files.get(itemPath), itemPath);
            files.put("models/item/" + id + ".json", item);
            if (BLOCKS.contains(id)) {
                // 旧 Forge 的四个圆石变种只在方块状态内指定纹理，物品使用同材质完整立方体。
                String path = "models/block/" + base + ".json";
                if (id.equals("multiblock")) {
                    var formed = parse(item);
                    formed.getAsJsonObject("textures").addProperty("all", PREFIX + "block/multiblock");
                    files.put(path, encode(formed));
                }
                if (id.equals("wastelandsthorn") || id.equals("luminousthistle")) {
                    var thorn = new JsonObject();
                    thorn.addProperty("parent", "minecraft:block/cross");
                    thorn.addProperty("render_type", "minecraft:cutout");
                    var texture = new JsonObject();
                    texture.addProperty("cross", PREFIX + "block/" + id);
                    thorn.add("textures", texture);
                    files.put(path, encode(thorn));
                }
                files.putIfAbsent(path, item);
                var normal = new JsonObject();
                normal.addProperty("model", PREFIX + "block/" + base);
                var variants = new JsonObject();
                if (id.equals("dreadgrass") || id.equals("fusedabyssalsand")) {
                    var rotations = new JsonArray();
                    for (int angle = 0; angle < 360; angle += 90) {
                        var rotated = normal.deepCopy();
                        rotated.addProperty("y", angle);
                        rotations.add(rotated);
                    }
                    if (id.equals("dreadgrass")) {
                        variants.add("snowy=false", rotations);
                        var snow = new JsonObject();
                        snow.addProperty("model", PREFIX + "block/dreadgrass_snowed");
                        variants.add("snowy=true", snow);
                    } else variants.add("", rotations);
                } else variants.add("", normal);
                var state = new JsonObject();
                state.add("variants", variants);
                files.put("blockstates/" + id + ".json", encode(state));
            }
        }
        // 为全部已注册物品生成 26.1.2 物品定义（items/<id>.json）与 8 套护甲装备资产（equipment/<suit>.json）。
        emitItemDefinitions(files, crystalColors);
        emitEquipmentAssets(files, input);
        // 旧版状态栏使用 18 像素图标，按索引从本地原包的状态图集中读取。
        try {
            var sheet = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(input.get("textures/misc/potionfx.png")));
            int x = 0;
            for (String effect : List.of("cplague", "dplague", "antimatter")) {
                var buffer = new java.io.ByteArrayOutputStream();
                javax.imageio.ImageIO.write(sheet.getSubimage(x, 198, 18, 18), "png", buffer);
                files.put("textures/mob_effect/" + effect + ".png", buffer.toByteArray());
                x += 18;
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        var english = language(input.get("lang/en_us.lang"));
        for (String path : input.keySet()) {
            if (!path.endsWith(".lang")) continue;
            Map<String, String> keys = new HashMap<>(english);
            keys.putAll(language(input.get(path)));
            var translations = new JsonObject();
            for (String fluid : List.of("fluid.liquidcoralium", "fluid.liquidantimatter"))
                translations.addProperty(fluid, keys.get(fluid));
            for (int i = 1; i <= 4; i++) translations.addProperty("tooltip.portalplacer." + i, keys.get("tooltip.portalplacer." + i));
            for (int i = 1; i <= 2; i++) translations.addProperty("message.portalplacer.error." + i, keys.get("message.portalplacer.error." + i));
            translations.addProperty("entity.abyssalcraft.powerstonetracker", keys.get("item.powerstonetracker.name"));
            String zombie = keys.get("entity.abyssalcraft.abyssalzombie.name");
            translations.addProperty("entity.abyssalcraft.abyssalzombie", zombie);
            translations.addProperty("item.abyssalcraft.abyssalzombie_spawn_egg",
                    path.startsWith("lang/zh_") ? zombie + "刷怪蛋" : zombie + " Spawn Egg");
            for (String mob : CREATURES) {
                String entity = "entity.abyssalcraft." + mob;
                String display = Objects.requireNonNull(keys.get(mob.equals("jzahar") ? "entity.abyssalcraft.Jzahar.name" : entity + ".name"));
                translations.addProperty(entity, display);
                translations.addProperty("item.abyssalcraft." + mob + "_spawn_egg",
                        display + (path.startsWith("lang/zh_") ? "刷怪蛋" : " Spawn Egg"));
            }
            String minion = keys.get("entity.abyssalcraft.jzaharminion.name");
            translations.addProperty("entity.abyssalcraft.jzaharminion", minion);
            translations.addProperty("item.abyssalcraft.jzaharminion_spawn_egg",
                    path.startsWith("lang/zh_") ? minion + "刷怪蛋" : minion + " Spawn Egg");
            String citizen = keys.get("entity.abyssalcraft.remnant.name");
            translations.addProperty("entity.abyssalcraft.remnant", citizen);
            translations.addProperty("item.abyssalcraft.remnant_spawn_egg",
                    path.startsWith("lang/zh_") ? citizen + "刷怪蛋" : citizen + " Spawn Egg");
            for (String key : keys.keySet()) if (key.startsWith("subtitle.abyssalcraft.abyssalzombie.")
                    || key.startsWith("subtitle.abyssalcraft.remnant.") || key.startsWith("subtitle.abyssalcraft.shadow.")
                    || key.startsWith("subtitle.abyssalcraft.chant.") || key.startsWith("subtitle.abyssalcraft.jzahar.") || key.startsWith("message.jzahar.")
                    || key.startsWith("subtitle.abyssalcraft.shoggoth.") || key.startsWith("subtitle.abyssalcraft.antiplayer.") || key.startsWith("subtitle.abyssalcraft.golem.") || key.startsWith("subtitle.abyssalcraft.dreadspawn.") || key.startsWith("subtitle.abyssalcraft.dreadguard.") || key.startsWith("subtitle.abyssalcraft.sacthoth.") || key.startsWith("subtitle.abyssalcraft.ghoul.") || key.startsWith("message.remnant."))
                translations.addProperty(key, keys.get(key));
            translations.addProperty("entity.abyssalcraft.primedodb", keys.get("entity.abyssalcraft.Primed ODB.name"));
            translations.addProperty("message.dreadaltar.up", path.startsWith("lang/zh_") ? "祭坛还需向上移动 %s 格。" : "Move the altar %s blocks higher.");
            translations.addProperty("message.dreadaltar.down", path.startsWith("lang/zh_") ? "祭坛还需向下移动 %s 格。" : "Move the altar %s blocks lower.");
            translations.addProperty("tooltip.odb", keys.get("tooltip.odb"));
            translations.addProperty("entity.abyssalcraft.primedodbcore", keys.get("entity.abyssalcraft.Primed ODB Core.name"));
            keys.forEach((key, value) -> {
                if (key.startsWith("necronomicon.")) translations.addProperty(key, value.replace("\\n", "\n"));
            });
            boolean chinese = path.startsWith("lang/zh_");
            if (!translations.has("subtitle.abyssalcraft.jzahar.shout"))
                translations.addProperty("subtitle.abyssalcraft.jzahar.shout", chinese ? "加扎尔咆哮" : "J'zahar shouts");
            translations.addProperty("block.abyssalcraft.fire", chinese ? "火焰" : "Fire");
            translations.addProperty("entity.abyssalcraft.coraliumarrow", chinese ? "珊瑚箭" : "Coralium Arrow");
            translations.addProperty("entity.abyssalcraft.blackhole", chinese ? "黑洞" : "Black Hole");
            translations.addProperty("entity.abyssalcraft.implosion", chinese ? "内爆" : "Implosion");
            translations.addProperty("entity.abyssalcraft.gatekeeperessence", keys.get("item.gatekeeperessence.name"));
            translations.addProperty("entity.abyssalcraft.spirititem", chinese ? "灵体运输物品" : "Spirit Item");
            translations.addProperty("entity.abyssalcraft.inkprojectile", chinese ? "墨汁弹" : "Ink Projectile");
            translations.addProperty("entity.abyssalcraft.dreadedcharge", chinese ? "恐惧能量弹" : "Dreaded Charge");
            translations.addProperty("entity.abyssalcraft.acidprojectile", chinese ? "酸液弹" : "Acid Projectile");
            translations.addProperty("entity.abyssalcraft.dreadslug", chinese ? "恐惧弹" : "Dread Slug");
            translations.addProperty("house.abyssalcraft.aborted", chinese ? "测试建筑未触发。" : "Structure test did not trigger.");
            translations.addProperty("house.abyssalcraft.inverted", chinese ? "反转小屋，还是没有门窗。" : "Inverted house, still missing its door and windows.");
            translations.addProperty("house.abyssalcraft.small", chinese ? "一间没有门窗的小屋。" : "A little house without a door or windows.");
            translations.addProperty("house.abyssalcraft.blocked", chinese ? "建筑范围内有受保护或未加载的位置。" : "The building area contains protected or unloaded positions.");
            boolean zhSpells = path.startsWith("lang/zh_");
            translations.addProperty("gui.acjei.transmutation", zhSpells ? "转化" : "Transmutation");
            translations.addProperty("gui.acjei.crystallization", zhSpells ? "结晶" : "Crystallization");
            translations.addProperty("gui.acjei.engraving", zhSpells ? "雕刻" : "Engraving");
            translations.addProperty("gui.acjei.ritual", zhSpells ? "仪式" : "Rituals");
            translations.addProperty("gui.acjei.creationritual", zhSpells ? "创造与注入仪式" : "Creation and infusion");
            translations.addProperty("gui.acjei.transformationritual", zhSpells ? "转化仪式" : "Transformation rituals");
            translations.addProperty("gui.acjei.fuel.transmutation", zhSpells ? "转化器燃料" : "Transmutator fuel");
            translations.addProperty("gui.acjei.fuel.crystallization", zhSpells ? "结晶器燃料" : "Crystallizer fuel");
            translations.addProperty("gui.acjei.materialization", zhSpells ? "物质化" : "Materialization");
            translations.addProperty("gui.acjei.upgrade", zhSpells ? "装备升级" : "Equipment upgrades");
            translations.addProperty("gui.acjei.rending", zhSpells ? "撕裂" : "Rending");
            translations.addProperty("gui.acjei.bag", zhSpells ? "需要装有足量材料的水晶袋" : "A crystal bag with enough crystals is required");
            translations.addProperty("gui.acjei.burn", zhSpells ? "燃烧时间 %s 刻" : "Burn time %s ticks");
            translations.addProperty("gui.acjei.inbag", zhSpells ? "将所需水晶装入袋中" : "Put crystals in a bag");
            translations.addProperty("necronomicon.inscribe", zhSpells ? "铭刻法术" : "Inscribe spells");
            translations.addProperty("necronomicon.spellindex", zhSpells ? "法术一览" : "Spell list");
            translations.addProperty("necronomicon.spellcost", zhSpells ? "每次消耗 %s PE" : "%s PE per cast");
            translations.addProperty("necronomicon.charged", zhSpells ? "蓄力施法" : "Charged cast");
            translations.addProperty("necronomicon.instant", zhSpells ? "瞬发" : "Instant cast");
            translations.addProperty("biome.abyssalcraft.coralium_infested_swamp", zhSpells ? "珊瑚侵染沼泽" : "Coralium Infested Swamp");
            translations.addProperty("biome.abyssalcraft.purged", path.equals("lang/zh_cn.lang") ? "肃清之地" : "Purged");
            String[] regions = {"darklands", "darklands_forest", "darklands_plains", "darklands_hills", "darklands_mountains",
                    "abyssal_wastelands", "dreadlands", "purified_dreadlands", "dreadlands_forest", "dreadlands_mountains", "omothol", "dark_realm"};
            String[] names = path.equals("lang/zh_cn.lang")
                    ? new String[]{"黑暗之地", "黑暗之地森林", "黑暗之地平原", "黑暗之地高地", "黑暗之地山脉",
                    "深渊荒原", "恐惧之地", "净化的恐惧之地", "恐惧之地森林", "恐惧之地山脉", "奥穆索", "黑暗领域"}
                    : new String[]{"Darklands", "Darklands Forest", "Darklands Plains", "Darklands Highland", "Darklands Mountains",
                    "Abyssal Wastelands", "Dreadlands", "Purified Dreadlands", "Dreadlands Forest", "Dreadlands Mountains", "Omothol", "Dark Realm"};
            for (int i = 0; i < regions.length; i++) translations.addProperty("biome.abyssalcraft." + regions[i], names[i]);
            TRANSLATIONS.forEach((id, key) -> {
                String name = Objects.requireNonNull(keys.get(key), key);
                if (decorativeStatue(id)) name = keys.get("decorativestatue.prefix").replace("%1$s", name).replace("%s", name);
                translations.addProperty(translation(id), name);
            });
            CRYSTALS.forEach((id, c) -> {
                String name = Objects.requireNonNull(keys.get("item.crystal." + c.element() + ".name"));
                if (!c.kind().equals("crystal")) name = keys.get(c.kind() + ".postfix").replace("%1$s", name).replace("%s", name);
                translations.addProperty(translation(id), name);
            });
            for (String effect : List.of("Cplague", "Dplague", "Antimatter")) {
                translations.addProperty("effect.abyssalcraft." + effect.toLowerCase(Locale.ROOT), keys.get("potion." + effect));
                for (String container : List.of("potion", "splash_potion", "lingering_potion", "tipped_arrow")) {
                    String name = container + ".effect." + effect;
                    translations.addProperty("item.minecraft." + name.toLowerCase(Locale.ROOT), keys.get(name));
                }
            }
            for (String damage : List.of("coralium", "dread", "antimatter", "shadow", "shoggoth_acid")) {
                for (String suffix : List.of("", ".player")) {
                    String key = "death.attack." + damage + suffix;
                    translations.addProperty(key, keys.get(key));
                }
            }
            for (String key : List.of("ac.amplifier.range", "ac.amplifier.duration", "ac.amplifier.power", "ac.text.deity", "ac.text.none",
                    "ac.text.amplifier", "container.abyssalcraft.energydepositioner", "container.abyssalcraft.rendingpedestal", "container.abyssalcraft.energycontainer", "container.abyssalcraft.tieredenergycontainer",
                    "container.abyssalcraft.statetransformer", "gui.abyssalcraft.statetransformer.insert",
                    "gui.abyssalcraft.statetransformer.extract", "tooltip.stonetablet.cursed", "tooltip.stonetablet.contents",
                    "tooltip.decorativestatue", "container.abyssalcraft.crystallizer", "container.abyssalcraft.transmutator", "container.abyssalcraft.materializer", "container.abyssalcraft.engraver", "tooltip.crystalbag", "container.abyssalcraft.crate", "tooltip.corb", "tooltip.oc", "tooltip.gatekeeperessence.1",
                    "tooltip.gatekeeperessence.2", "tooltip.corbow.1", "tooltip.corbow.2"))
                translations.addProperty(key, Objects.requireNonNull(keys.get(key), key).replace("%d", "%s").replace("%1$d", "%1$s"));
            keys.forEach((k, v) -> {
                if (k.startsWith("advancements.abyssalcraft.") || k.startsWith("ac.spell.") || k.startsWith("ac.structure.") || k.startsWith("ac.amplifier.") || k.startsWith("message.ritual.") || k.startsWith("ac.ritual.") || k.startsWith("message.dreadaltar") || k.startsWith("message.asorah.") || k.startsWith("message.chagaroth.") || k.startsWith("message.sacthoth.") || k.startsWith("key.configurator_") || k.startsWith("tooltip.configurator.") ||
                        k.startsWith("message.configurator.") || k.startsWith("message.spiritaltar."))
                    translations.addProperty(k, v);
            });
            for (String name : List.of("key.abyssalcraft.category", "key.staff_mode.desc", "key.use_cage.desc",
                    "tooltip.staff", "tooltip.staff.mode.1", "tooltip.staff.mode.2", "tooltip.eoa", "tooltip.soulreaper"))
                translations.addProperty(name, Objects.requireNonNull(keys.get(name), name));
            translations.addProperty("tooltip.abyssalcraft.caged", path.startsWith("lang/zh_") ? "已捕获实体：%s" : "Captured Entity: %s");
            translations.addProperty("tooltip.abyssalcraft.capture", path.startsWith("lang/zh_") ? "按 %s 捕获生物" : "Press %s to capture a mob");
            translations.addProperty("tooltip.abyssalcraft.antidote", path.startsWith("lang/zh_") ? "剩余 %s 次" : "%s uses left");
            translations.addProperty("tooltip.abyssalcraft.cloth", path.startsWith("lang/zh_") ? "已使用 %s / 20 次" : "Uses: %s / 20");
            translations.addProperty("tooltip.abyssalcraft.upgrade", "%s → %s");
            for (String effect : List.of("coralium", "dread", "light_pierce", "iron_wall", "sapping", "multi_rend")) {
                String key = "enchantment.abyssalcraft." + effect;
                translations.addProperty(key, Objects.requireNonNull(keys.get(key)));
                translations.addProperty(key + ".desc", Objects.requireNonNull(keys.get(key + ".desc")));
            }
            for (String energy : List.of("abyssal", "dread", "omothol", "shadow")) {
                String key = "tooltip.drainstaff.energy." + energy;
                translations.addProperty(key, Objects.requireNonNull(keys.get(key)));
            }
            for (String tab : TABS) translations.addProperty("itemGroup." + tab, keys.get("itemGroup." + tab));
            translations.addProperty("tooltip.abyssalcraft.crystal", keys.get("tooltip.crystal"));
            translations.addProperty("tooltip.abyssalcraft.gems", path.startsWith("lang/zh_") ? "%s 颗宝石" : "%s Gems");
            files.put(path.replace(".lang", ".json"), encode(translations));
        }
        com.mojang.logging.LogUtils.getLogger().debug("Prepared {} OBJ materials for the block atlas, {} local language files, and cleared {} transparent RGB pixels across {} emissive eye textures",
                files.keySet().stream().filter(path -> path.endsWith(".mtl")).count(),
                files.keySet().stream().filter(path -> path.startsWith("lang/")).count(),
                cleanedEyePixels, cleanedEyeTextures);
        return Map.of(NS, Map.copyOf(files));
    }

    private static JsonObject itemRef(String modelId) {
        var obj = new JsonObject();
        obj.addProperty("type", "minecraft:model");
        obj.addProperty("model", modelId);
        return obj;
    }

    private static void wrapItem(Map<String, byte[]> files, String id, JsonObject model) {
        var root = new JsonObject();
        root.add("model", model);
        files.put("items/" + id + ".json", encode(root));
    }

    private static void emitSimpleItem(Map<String, byte[]> files, String id, JsonArray tints) {
        var model = itemRef(PREFIX + "item/" + id);
        if (tints != null && !tints.isEmpty()) model.add("tints", tints);
        wrapItem(files, id, model);
    }

    private static void emitFluidBucketItem(Map<String, byte[]> files, String id, String fluidId) {
        var model = new JsonObject();
        model.addProperty("type", "neoforge:fluid_container");
        model.addProperty("fluid", fluidId);
        var textures = new JsonObject();
        textures.addProperty("base", "minecraft:item/bucket");
        textures.addProperty("fluid", "neoforge:item/mask/bucket_fluid");
        model.add("textures", textures);
        wrapItem(files, id, model);
    }

    private static JsonObject constantTint(int rgb) {
        var tint = new JsonObject();
        tint.addProperty("type", "minecraft:constant");
        tint.addProperty("value", 0xFF000000 | rgb);
        return tint;
    }

    private static JsonObject conditionItem(String property, JsonObject onTrue, JsonObject onFalse) {
        var node = new JsonObject();
        node.addProperty("type", "minecraft:condition");
        node.addProperty("property", property);
        node.add("on_true", onTrue);
        node.add("on_false", onFalse);
        return node;
    }

    private static JsonObject rangeEntry(double threshold, JsonObject model) {
        var entry = new JsonObject();
        entry.addProperty("threshold", threshold);
        entry.add("model", model);
        return entry;
    }

    private static void emitItemDefinitions(Map<String, byte[]> files, int[] crystalColors) {
        for (String id : ITEMS) {
            if (id.equals("cwater") || id.equals("antiwater") || id.equals("ritualaltar") || id.equals("ritualpedestal")) continue;
            var crystal = CRYSTALS.get(id);
            if (crystal != null) {
                var tints = new JsonArray();
                tints.add(constantTint(crystalColors[crystal.index()]));
                emitSimpleItem(files, id, tints);
                continue;
            }
            if (id.equals("corbow")) {
                var entries = new JsonArray();
                entries.add(rangeEntry(0.65, itemRef(PREFIX + "item/corbow_pulling_1")));
                entries.add(rangeEntry(0.9, itemRef(PREFIX + "item/corbow_pulling_2")));
                var pulling = new JsonObject();
                pulling.addProperty("type", "minecraft:range_dispatch");
                pulling.addProperty("property", "minecraft:use_duration");
                pulling.addProperty("scale", 0.05);
                pulling.add("fallback", itemRef(PREFIX + "item/corbow_pulling_0"));
                pulling.add("entries", entries);
                wrapItem(files, id, conditionItem("minecraft:using_item", pulling, itemRef(PREFIX + "item/corbow")));
                continue;
            }
            if (id.equals("staff")) {
                wrapItem(files, id, conditionItem(PREFIX + "staff_rending",
                        itemRef(PREFIX + "item/staff2"), itemRef(PREFIX + "item/staff")));
                continue;
            }
            if (id.equals("interdimensionalcage")) {
                wrapItem(files, id, conditionItem(PREFIX + "cage_captured",
                        itemRef(PREFIX + "item/interdimensionalcage_captured"), itemRef(PREFIX + "item/interdimensionalcage")));
                continue;
            }
            if (id.equals("stonetablet")) {
                wrapItem(files, id, conditionItem(PREFIX + "tablet_cursed",
                        itemRef(PREFIX + "item/stonetablet_cursed"), itemRef(PREFIX + "item/stonetablet")));
                continue;
            }
            if (id.equals("configurator")) {
                var entries = new JsonArray();
                entries.add(rangeEntry(0.0, itemRef(PREFIX + "item/configurator_0")));
                entries.add(rangeEntry(0.5, itemRef(PREFIX + "item/configurator_1")));
                entries.add(rangeEntry(1.0, itemRef(PREFIX + "item/configurator_2")));
                var select = new JsonObject();
                select.addProperty("type", "minecraft:range_dispatch");
                select.addProperty("property", PREFIX + "configurator_mode");
                select.add("fallback", itemRef(PREFIX + "item/configurator"));
                select.add("entries", entries);
                wrapItem(files, id, select);
                continue;
            }
            if (id.equals("coralium_antidote") || id.equals("dread_antidote")) {
                var entries = new JsonArray();
                for (int i = 1; i <= 4; i++) entries.add(rangeEntry(i * 0.2, itemRef(PREFIX + "item/" + id + "_" + i)));
                var select = new JsonObject();
                select.addProperty("type", "minecraft:range_dispatch");
                select.addProperty("property", PREFIX + "antidote_content");
                select.add("fallback", itemRef(PREFIX + "item/" + id));
                select.add("entries", entries);
                wrapItem(files, id, select);
                continue;
            }
            if (List.of("scroll_basic", "scroll_lesser", "scroll_moderate", "scroll_greater").contains(id)) {
                var inscribed = itemRef(PREFIX + "item/" + id + "_inscribed");
                var tints = new JsonArray();
                var white = new JsonObject();
                white.addProperty("type", "minecraft:constant");
                white.addProperty("value", 0xFFFFFFFF);
                var spellTint = new JsonObject();
                spellTint.addProperty("type", PREFIX + "scroll_spell");
                tints.add(white);
                tints.add(spellTint);
                inscribed.add("tints", tints);
                wrapItem(files, id, conditionItem(PREFIX + "scroll_inscribed", inscribed, itemRef(PREFIX + "item/" + id)));
                continue;
            }
            emitSimpleItem(files, id, null);
        }
        // 为模型目录中的纯方块状态辅助物品补齐定义，避免缺失警告。
        if (files.containsKey("models/item/fire.json") && !files.containsKey("items/fire.json"))
            emitSimpleItem(files, "fire", null);
    }

    private static void emitEquipmentAssets(Map<String, byte[]> files, Map<String, byte[]> input) {
        for (String suit : List.of("abyssalnite", "dread", "coralium", "coraliump", "depths", "dreadium", "dreadiums", "ethaxium")) {
            var layers = new JsonObject();
            for (String slot : List.of("humanoid", "humanoid_baby", "humanoid_leggings")) {
                var entry = new JsonObject();
                entry.addProperty("texture", PREFIX + suit);
                var list = new JsonArray();
                list.add(entry);
                layers.add(slot, list);
            }
            var asset = new JsonObject();
            asset.add("layers", layers);
            files.put("equipment/" + suit + ".json", encode(asset));
            byte[] outer = input.get("textures/armor/" + suit + "_1.png");
            byte[] inner = input.get("textures/armor/" + suit + "_2.png");
            if (outer != null) {
                files.put("textures/entity/equipment/humanoid/" + suit + ".png", outer);
                files.put("textures/entity/equipment/humanoid_baby/" + suit + ".png", outer);
            }
            if (inner != null) files.put("textures/entity/equipment/humanoid_leggings/" + suit + ".png", inner);
        }
    }

    private static final Map<String, int[]> EGG_COLORS = Map.ofEntries(
            Map.entry("abyssalzombie", new int[]{0x36A880, 0x052824}),
            Map.entry("remnant", new int[]{0x133133, 0x342122}),
            Map.entry("jzaharminion", new int[]{0x133133, 0x342122}),
            Map.entry("shadowcreature", new int[]{0x000000, 0xFFFFFF}),
            Map.entry("shadowmonster", new int[]{0x000000, 0xFFFFFF}),
            Map.entry("shadowbeast", new int[]{0x000000, 0xFFFFFF}),
            Map.entry("shadowboss", new int[]{0x000000, 0xFFFFFF}),
            Map.entry("omotholghoul", new int[]{0x133133, 0x342122}),
            Map.entry("depthsghoul", new int[]{0x36A880, 0x012626}),
            Map.entry("gskeleton", new int[]{0xD6D6C9, 0xC6C7AD}),
            Map.entry("coraliumsquid", new int[]{0x014e43, 0x148f7e}),
            Map.entry("dreadguard", new int[]{0xE60000, 0xCC0000}),
            Map.entry("chagarothfist", new int[]{0xE60000, 0xCC0000}),
            Map.entry("chagarothspawn", new int[]{0xE60000, 0xCC0000}),
            Map.entry("dreadspawn", new int[]{0xE60000, 0xCC0000}),
            Map.entry("greaterdreadspawn", new int[]{0xE60000, 0xCC0000}),
            Map.entry("lesserdreadbeast", new int[]{0xE60000, 0xCC0000}),
            Map.entry("chagaroth", new int[]{0xE60000, 0xCC0000}),
            Map.entry("abygolem", new int[]{0x8A00E6, 0x6100A1}),
            Map.entry("dreadgolem", new int[]{0xE60000, 0xCC0000}),
            Map.entry("dreadling", new int[]{0xE60000, 0xCC0000}),
            Map.entry("evilpig", new int[]{15771042, 14377823}),
            Map.entry("evilcow", new int[]{4470310, 10592673}),
            Map.entry("evilchicken", new int[]{10592673, 16711680}),
            Map.entry("evilsheep", new int[]{15198183, 16758197}),
            Map.entry("demonpig", new int[]{15771042, 14377823}),
            Map.entry("demoncow", new int[]{4470310, 10592673}),
            Map.entry("demonchicken", new int[]{10592673, 16711680}),
            Map.entry("demonsheep", new int[]{15198183, 16758197}),
            Map.entry("antibat", new int[]{0xFFFFFF, 0xFFFFFF}),
            Map.entry("antichicken", new int[]{0xFFFFFF, 0xFFFFFF}),
            Map.entry("anticow", new int[]{0xFFFFFF, 0xFFFFFF}),
            Map.entry("antipig", new int[]{0xFFFFFF, 0xFFFFFF}),
            Map.entry("antiplayer", new int[]{0xFFFFFF, 0xFFFFFF}),
            Map.entry("antiskeleton", new int[]{0xFFFFFF, 0xFFFFFF}),
            Map.entry("antispider", new int[]{0xFFFFFF, 0xFFFFFF}),
            Map.entry("anticreeper", new int[]{0xFFFFFF, 0xFFFFFF}),
            Map.entry("antizombie", new int[]{0xFFFFFF, 0xFFFFFF}),
            Map.entry("antiabyssalzombie", new int[]{0xFFFFFF, 0xFFFFFF}),
            Map.entry("antighoul", new int[]{0xFFFFFF, 0xFFFFFF}),
            Map.entry("shuboffspring", new int[]{0x2B2929, 0x211F1D}),
            Map.entry("lessershoggoth", new int[]{0x133133, 0x342122}),
            Map.entry("dragonminion", new int[]{0x433434, 0x344344}),
            Map.entry("dragonboss", new int[]{0x476767, 0x768833}),
            Map.entry("jzahar", new int[]{0x133133, 0x342122}));

    private static void emitSpawnEggs(Map<String, byte[]> files) {
        files.computeIfAbsent("textures/item/egg_0.png", ignored -> eggMask(false));
        files.computeIfAbsent("textures/item/egg_1.png", ignored -> eggMask(true));
        var geometry = new JsonObject();
        geometry.addProperty("parent", "minecraft:item/generated");
        var textures = new JsonObject();
        textures.addProperty("layer0", PREFIX + "item/egg_0");
        textures.addProperty("layer1", PREFIX + "item/egg_1");
        geometry.add("textures", textures);
        byte[] sharedModel = encode(geometry);
        var allMobs = new ArrayList<String>(List.of("abyssalzombie", "remnant", "jzaharminion"));
        allMobs.addAll(CREATURES);
        for (String mob : allMobs) {
            String id = mob + "_spawn_egg";
            files.put("models/item/" + id + ".json", sharedModel);
            int[] pair = Objects.requireNonNull(EGG_COLORS.get(mob), mob);
            var tints = new JsonArray();
            tints.add(constantTint(pair[0]));
            tints.add(constantTint(pair[1]));
            emitSimpleItem(files, id, tints);
        }
    }

    private static byte[] eggMask(boolean spots) {
        var image = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        int[] widths = {0, 2, 3, 4, 4, 5, 5, 6, 6, 6, 6, 5, 5, 4, 2, 0};
        for (int y = 1; y <= 14; y++) {
            for (int x = 8 - widths[y]; x < 8 + widths[y]; x++) {
                double dx = x - 7.5;
                boolean rim = Math.abs(dx) >= Math.min(widths[y] - 1, Math.min(widths[y - 1], widths[y + 1]));
                if (spots && (rim || !(eggNear(x, y, 7, 4) || eggNear(x, y, 10, 8)
                        || eggNear(x, y, 5, 10) || eggNear(x, y, 9, 12) || x == 5 && y == 7))) continue;
                int tone = rim ? 90 : Math.min(255, (int)(264 - 6 * y - 7 * dx - dx * dx * 2));
                image.setRGB(x, y, 0xFF000000 | tone * 0x010101);
            }
        }
        var bytes = new java.io.ByteArrayOutputStream();
        try (var output = new javax.imageio.stream.MemoryCacheImageOutputStream(bytes)) {
            javax.imageio.ImageIO.write(image, "png", output);
            output.flush();
        } catch (java.io.IOException error) {
            throw new java.io.UncheckedIOException(error);
        }
        return bytes.toByteArray();
    }

    private static boolean eggNear(int x, int y, int cx, int cy) {
        return Math.abs(x - cx) + Math.abs(y - cy) <= 1;
    }

    // 1.20.1 的 RenderType.eyes 采用加法混合且不做 Alpha 裁切，需在内存中清除完全透明像素的隐藏 RGB。
    private static byte[] clearTransparentRgb(byte[] raw, int[] cleared) {
        try {
            var source = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(raw));
            if (source == null) return raw;
            int width = source.getWidth(), height = source.getHeight();
            int count = 0;
            var cleaned = new java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int argb = source.getRGB(x, y);
                    if ((argb >>> 24) == 0) {
                        if ((argb & 0x00ffffff) != 0) count++;
                        cleaned.setRGB(x, y, 0);
                    } else cleaned.setRGB(x, y, argb);
                }
            }
            if (count == 0) return raw;
            cleared[0] = count;
            var buffer = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(cleaned, "png", buffer);
            return buffer.toByteArray();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static String translation(String id) {
        return (BLOCKS.contains(id) ? "block." : "item.") + NS + "." + id;
    }
    private static Map<String, String> language(byte[] data) {
        Map<String, String> result = new HashMap<>();
        new String(data, StandardCharsets.UTF_8).replace("\uFEFF", "").lines().forEach(line -> {
            int separator = line.indexOf('=');
            if (separator > 0 && !line.startsWith("#") && separator < line.length() - 1)
                result.put(line.substring(0, separator), line.substring(separator + 1));
        });
        return result;
    }
}
