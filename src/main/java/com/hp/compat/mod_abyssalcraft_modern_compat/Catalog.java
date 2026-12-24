package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

// 由 1.11.3 注册名和元数据建立映射。游戏侧与离线核对使用相同清单。
final class Catalog {
    static boolean activeStatue(String id) {
        return id.endsWith("statue") && !decorativeStatue(id);
    }
    static boolean decorativeStatue(String id) {
        return id.startsWith("decorative") && id.endsWith("statue");
    }

    static final String NS = "abyssalcraft";
    static final String PREFIX = NS + ":";
    record Mineral(float strength, float resistance, String color, boolean metal) {}
    record Crystal(int index, String kind, String element, String formula) {}
    static final Map<String, Mineral> ROCKS = new LinkedHashMap<>();
    static final Map<String, Crystal> CRYSTALS = new LinkedHashMap<>();
    static final Map<String, String> TRANSLATIONS = new LinkedHashMap<>();
    static final Map<String, String> LEGACY = new HashMap<>();
    record Building(String kind, String base, float hardness, float resistance, String color,
                    boolean wood, int level, String side, String top) {}
    static final Map<String, Building> BUILDINGS = new LinkedHashMap<>();
    static final List<String> RECIPES = lines("recipes");
    static final List<String> GHOUL_VARIANTS = List.of("depths_ghoul", "depths_ghoul_pete", "depths_ghoul_wilson", "depths_ghoul_orange");
    static final List<String> GHOUL_HEADS = List.of("dghead", "phead", "whead", "ohead");
    static final List<String> ENCOUNTERS = List.of("chagarothspawner", "dreadguardspawner",
            "gatekeeperminionspawner", "jzaharspawner", "shoggothbiomass");
    static final List<String> RITUAL_STONES = List.of("cobblestone", "darkstone_cobblestone", "abyssal_stone_brick", "coralium_stone_brick", "dreadstone_brick", "abyssalnite_stone_brick", "ethaxium_brick", "dark_ethaxium_brick");
    static final Set<String> BLOCKS = new LinkedHashSet<>();
    static final Set<String> ITEMS = new LinkedHashSet<>();
    static final List<String> TABS = List.of("acblocks", "acitems", "actools", "acctools", "acfood", "accrystals", "accoins", "acdblocks", "acspells");

    static final List<String> FLAMES = List.of("coraliumfire", "dreadfire", "omotholfire", "fire");
    static final List<String> PLANTS = List.of("dltleaves", "dltsapling", "dreadleaves", "dreadsapling", "wastelandsthorn", "luminousthistle");
    static final List<String> SOILS = List.of("dreadgrass", "dreadlandsdirt", "abyssalsand", "fusedabyssalsand");

    record Potential(String kind, int tier, int capacity, int range, int drain, int send) {}
    static final Map<String, Potential> POWER = new LinkedHashMap<>();

    static {
        for (String row : lines("keys")) {
            String[] v = row.split(" ");
            TRANSLATIONS.put(v[0], v[1]);
        }
        for (String row : lines("stone")) {
            String[] v = row.split(" ");
            ROCKS.put(v[0], new Mineral(Float.parseFloat(v[1]), Float.parseFloat(v[2]), v[3], v[4].equals("METAL")));
        }
        BLOCKS.addAll(ROCKS.keySet());
        for (String row : lines("buildings")) {
            String[] v = row.split(" ");
            BUILDINGS.put(v[0], new Building(v[1], v[2], Float.parseFloat(v[3]), Float.parseFloat(v[4]),
                    v[5], v[6].equals("wood"), Integer.parseInt(v[7]), v[8], v[9]));
        }
        BLOCKS.addAll(BUILDINGS.keySet());
        BLOCKS.add("crate");
        BLOCKS.add("multiblock");
        BLOCKS.addAll(List.of("ritualaltar", "ritualpedestal"));
        BLOCKS.add("engraver");
        BLOCKS.add("engraver_on");
        BLOCKS.addAll(ENCOUNTERS);
        BLOCKS.addAll(GHOUL_HEADS);
        BLOCKS.add("crystallizer");
        BLOCKS.add("transmutator");
        BLOCKS.add("materializer");
        BLOCKS.add("spirit_altar");
        BLOCKS.add("statetransformer");
        BLOCKS.add("energydepositioner");
        BLOCKS.add("shoggothblock");
        BLOCKS.add("odbcore");
        BLOCKS.add("odb");
        BLOCKS.addAll(List.of("dreadaltarbottom", "dreadaltartop"));
        BLOCKS.add("psdl");
        BLOCKS.addAll(List.of("abyssalsandglass", "solidlava", "calcifiedstone"));
        BLOCKS.add("cwater");
        BLOCKS.add("antiwater");
        BLOCKS.addAll(GatewayRoute.PORTALS);
        BLOCKS.addAll(FLAMES);
        BLOCKS.addAll(PLANTS);
        BLOCKS.addAll(SOILS);
        for (String row : lines("potential")) {
            String[] v = row.split(" ");
            POWER.put(v[0], new Potential(v[1], Integer.parseInt(v[2]), Integer.parseInt(v[3]),
                    Integer.parseInt(v[4]), Integer.parseInt(v[5]), Integer.parseInt(v[6])));
        }
        BLOCKS.addAll(POWER.keySet());
        TRANSLATIONS.keySet().stream().filter(id -> activeStatue(id) || decorativeStatue(id)).forEach(BLOCKS::add);
        ITEMS.addAll(TRANSLATIONS.keySet());
        ITEMS.add("fire");
        var elements = lines("elements");
        for (String kind : List.of("crystal", "crystalshard", "crystalfragment", "crystalcluster")) {
            for (int index = 0; index < elements.size(); index++) {
                String[] v = elements.get(index).split(" ");
                String id = kind + "_" + v[0].toLowerCase(Locale.ROOT);
                CRYSTALS.put(id, new Crystal(index, kind, v[0], v[1]));
                if (kind.equals("crystalcluster")) BLOCKS.add(id);
                ITEMS.add(id);
            }
        }
        for (String row : lines("variants")) {
            String[] v = row.split(" ");
            if (!ITEMS.contains(v[2]) || LEGACY.put(v[0] + "/" + v[1], v[2]) != null)
                throw new IllegalStateException("Invalid variant " + row);
        }
    }

    static List<String> lines(String key) {
        try (var stream = Catalog.class.getResourceAsStream("/abyssalcompat/" + key + ".txt")) {
            if (stream == null) throw new IOException("Missing catalog " + key);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8).lines().filter(s -> !s.isBlank()).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
