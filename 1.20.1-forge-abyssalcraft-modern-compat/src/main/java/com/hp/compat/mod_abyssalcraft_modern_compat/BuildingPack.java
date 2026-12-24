package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.hp.compat.mod_abyssalcraft_modern_compat.Catalog.*;

// 通用形状走当前版本的方块模板。纹理只指向校验过的本地原包。
final class BuildingPack {
    private static final String[] DIRECTIONS = {"north", "east", "south", "west"};
    private final Map<String, byte[]> output;
    private final String name, side, top;
    private final JsonObject variants = new JsonObject();
    private final JsonArray parts = new JsonArray();
    private String icon = "";

    private BuildingPack(Map<String, byte[]> output, String name, Building spec) {
        this.output = output;
        this.name = name;
        this.side = PREFIX + "block/" + spec.side();
        this.top = PREFIX + "block/" + spec.top();
    }

    static void emit(Map<String, byte[]> files, String id, Building spec) {
        var builder = new BuildingPack(files, id, spec);
        builder.generate(spec);
    }

    private void generate(Building spec) {
        switch (spec.kind()) {
            case "log", "pillar" -> log();
            case "light" -> {
                model("", "cube_column", "side", side, "end", top);
                variant("", "", 0, 0, false);
            }
            case "monolith" -> {
                model("", "template_wall_post", "wall", side);
                variant("", "", 0, 0, false);
            }
            case "singleslab" -> {
                horizontal("", "slab");
                horizontal("_top", "slab_top");
                variant("type=bottom", "", 0, 0, false);
                variant("type=top", "_top", 0, 0, false);
                variants.add("type=double", apply(spec.base(), 0, 0, false));
            }
            case "stairs" -> stairs();
            case "button" -> button();
            case "pressureplate" -> {
                model("", "pressure_plate_up", "texture", side);
                model("_down", "pressure_plate_down", "texture", side);
                variant("powered=false", "", 0, 0, false);
                variant("powered=true", "_down", 0, 0, false);
            }
            case "door" -> door();
            case "wall", "fence" -> connections(spec.kind().equals("wall"));
            case "brick", "basic" -> {
                model("", "cube_all", "all", side);
                variant("", "", 0, 0, false);
            }
            default -> throw new IllegalArgumentException(spec.kind());
        }
        var state = new JsonObject();
        if (parts.isEmpty()) state.add("variants", variants);
        else state.add("multipart", parts);
        put("blockstates/" + name, state);
        if (!spec.kind().equals("door")) {
            var item = new JsonObject();
            item.addProperty("parent", PREFIX + "block/" + name + icon);
            put("models/item/" + name, item);
        }
    }

    private void put(String key, JsonObject file) {
        output.put(key + ".json", file.toString().getBytes(StandardCharsets.UTF_8));
    }

    private void model(String suffix, String parent, String... textures) {
        var json = new JsonObject();
        json.addProperty("parent", "minecraft:block/" + parent);
        if (parent.startsWith("door_")) json.addProperty("render_type", "minecraft:cutout");
        var bindings = new JsonObject();
        for (int i = 0; i < textures.length; i += 2) bindings.addProperty(textures[i], textures[i + 1]);
        json.add("textures", bindings);
        put("models/block/" + name + suffix, json);
    }
    private void horizontal(String suffix, String parent) {
        model(suffix, parent, "side", side, "top", top, "bottom", top);
    }

    private static JsonObject apply(String id, int x, int y, boolean lock) {
        var result = new JsonObject();
        result.addProperty("model", PREFIX + "block/" + id);
        if (x != 0) result.addProperty("x", x);
        if (y % 360 != 0) result.addProperty("y", Math.floorMod(y, 360));
        if (lock) result.addProperty("uvlock", true);
        return result;
    }

    private void variant(String key, String suffix, int x, int y, boolean lock) {
        variants.add(key, apply(name + suffix, x, y, lock));
    }

    private void log() {
        boolean overlay = name.equals("dltlog2");
        if (overlay) {
            var model = JsonParser.parseString(new String(output.get("models/block/dltlog_2.json"), StandardCharsets.UTF_8)).getAsJsonObject();
            model.addProperty("render_type", "minecraft:cutout");
            put("models/block/" + name, model);
        } else {
            model("", "cube_column", "side", side, "end", top);
            model("_horizontal", "cube_column_horizontal", "side", side, "end", top);
        }
        String across = overlay ? "" : "_horizontal";
        boolean timber = name.equals("dltlog") || name.equals("dreadlog") || overlay;
        String plain = timber ? ",bark=false" : "";
        variant("axis=y" + plain, "", 0, 0, false);
        variant("axis=x" + plain, across, 90, 90, false);
        variant("axis=z" + plain, across, 90, 0, false);
        if (timber) variants.add("bark=true", apply(overlay ? "dltlog_bark_2" : name + "_bark", 0, 0, false));
    }

    private void stairs() {
        horizontal("", "stairs");
        horizontal("_inner", "inner_stairs");
        horizontal("_outer", "outer_stairs");
        for (int i = 0; i < 4; i++) {
            for (String half : List.of("top", "bottom")) {
                boolean upper = half.equals("top");
                for (String shape : List.of("straight", "inner_left", "outer_left", "inner_right", "outer_right")) {
                    String suffix = shape.equals("straight") ? "" : "_" + shape.substring(0, 5);
                    int y = i * 90 - 90;
                    if (shape.endsWith("left")) y -= 90;
                    if (upper && !suffix.isEmpty()) y += 90;
                    variant("facing=" + DIRECTIONS[i] + ",half=" + half + ",shape=" + shape,
                            suffix, upper ? 180 : 0, y, upper || y % 360 != 0);
                }
            }
        }
    }

    private void button() {
        icon = "_inventory";
        model(icon, "button_inventory", "texture", side);
        model("", "button", "texture", side);
        model("_pressed", "button_pressed", "texture", side);
        for (int i = 0; i < 4; i++) {
            for (String face : List.of("ceiling", "wall", "floor")) {
                int x = face.equals("ceiling") ? 180 : face.equals("wall") ? 90 : 0;
                for (boolean pressed : List.of(true, false))
                    variant("face=" + face + ",facing=" + DIRECTIONS[i] + ",powered=" + pressed,
                            pressed ? "_pressed" : "", x, i * 90 + (x == 180 ? 180 : 0), x == 90);
            }
        }
    }

    private void door() {
        for (String half : List.of("upper", "lower")) {
            for (String hinge : List.of("left", "right")) {
                for (boolean open : List.of(true, false)) {
                    String suffix = (half.equals("upper") ? "_top_" : "_bottom_") + hinge + (open ? "_open" : "");
                    model(suffix, "door" + suffix, "bottom", side, "top", top);
                    for (int i = 0; i < 4; i++) {
                        int y = i * 90 - 90 + (!open ? 0 : hinge.equals("left") ? 90 : -90);
                        variant("facing=" + DIRECTIONS[i] + ",half=" + half + ",hinge=" + hinge + ",open=" + open,
                                suffix, 0, y, false);
                    }
                }
            }
        }
    }

    private void connections(boolean wall) {
        icon = "_inventory";
        String key = wall ? "wall" : "texture";
        String base = wall ? "template_wall" : "fence";
        model(icon, wall ? "wall_inventory" : "fence_inventory", key, side);
        model("_post", base + "_post", key, side);
        model("_side", base + "_side", key, side);
        part("_post", wall ? "up" : null, "true", 0);
        if (wall) model("_side_tall", "template_wall_side_tall", key, side);
        for (int i = 0; i < 4; i++) {
            part("_side", DIRECTIONS[i], wall ? "low" : "true", i * 90);
            if (wall) part("_side_tall", DIRECTIONS[i], "tall", i * 90);
        }
    }
    private void part(String suffix, String key, String value, int y) {
        var json = new JsonObject();
        if (key != null) {
            var when = new JsonObject();
            when.addProperty(key, value);
            json.add("when", when);
        }
        json.add("apply", apply(name + suffix, 0, y, !suffix.equals("_post")));
        parts.add(json);
    }
}
