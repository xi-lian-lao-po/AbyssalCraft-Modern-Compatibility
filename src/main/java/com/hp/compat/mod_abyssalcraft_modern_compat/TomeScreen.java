package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import org.lwjgl.glfw.GLFW;

final class TomeScreen extends AbstractContainerScreen<Tome.Reader> {
    private static final int RED = 0x992323, INK = 0x332116;
    private final ResourceLocation cover;
    private final Map<String, Map<String, List<Integer>>> index = new LinkedHashMap<>();
    private final Map<String, Diagram> diagrams = new HashMap<>();
    private final List<Link> links = new ArrayList<>();
    private String group, chapter;
    private int spread, scroll, overflow;
    private ItemStack tooltip = ItemStack.EMPTY;
    private Component hint;

    private record Link(int x, int y, int width, Runnable click) {
        boolean hit(double mx, double my) { return mx >= x && mx < x + width && my >= y && my < y + 13; }
    }
    private record Diagram(ItemStack result, ItemStack[][] inputs) {}

    TomeScreen(Tome.Reader reader, Inventory player, Component title) {
        super(reader, player, title);
        imageWidth = 255;
        imageHeight = 192;
        cover = texture(Tome.BOOKS.get(reader.tier));
        for (int i = reader.visible.nextSetBit(0); i >= 0; i = reader.visible.nextSetBit(i + 1)) {
            var page = Tome.Pages.ALL.get(i);
            if (page.display().startsWith("spell:") && !reader.unlocked.get(i)) continue;
            index.computeIfAbsent(page.group(), k -> new LinkedHashMap<>())
                    .computeIfAbsent(page.chapter(), k -> new ArrayList<>()).add(i);
        }
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/gui/" + name + ".png");
    }
    private static ItemStack stack(String spec) {
        if (spec.equals("-")) return ItemStack.EMPTY;
        String[] parts = spec.split("[*]");
        String id = Catalog.ITEMS.contains(parts[0]) ? parts[0] : Catalog.LEGACY.getOrDefault(parts[0] + "/0", parts[0]);
        var key = ResourceLocation.parse(id.contains(":") ? id : Catalog.PREFIX + id);
        var item = BuiltInRegistries.ITEM.getOptional(key).orElse(null);
        if (item == null || item == Items.AIR) return ItemStack.EMPTY;
        return new ItemStack(item, parts.length > 1 ? Integer.parseInt(parts[1]) : 1);
    }

    private Diagram resolve(String spec) {
        var grid = new ItemStack[9][];
        if (spec.startsWith("ench:") && minecraft.level != null) {
            var enchants = minecraft.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            var key = ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.fromNamespaceAndPath(Catalog.NS, spec.substring(5)));
            var enchant = enchants.get(key).orElse(null);
            var result = enchant == null ? ItemStack.EMPTY : EnchantedBookItem.createForEnchantment(
                    new EnchantmentInstance(enchant, spec.equals("ench:sapping") ? enchant.value().getMaxLevel() : 1));
            return new Diagram(result, grid);
        }
        String[] items = spec.substring(spec.indexOf(':') + 1).split(",");
        var result = stack(items[0]);
        if (items.length == 10) {
            for (int i = 0; i < 9; i++) grid[i] = new ItemStack[]{stack(items[i + 1])};
        } else if (spec.startsWith("recipe:") && !result.isEmpty() && minecraft.level != null) {
            var level = minecraft.level;
            for (var holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
                var recipe = holder.value();
                var output = recipe.getResultItem(level.registryAccess());
                if (!ItemStack.isSameItem(output, result) || recipe.getIngredients().isEmpty()) continue;
                int width = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
                if (width < 1 || width > 3 || recipe.getIngredients().size() > width * 3) continue;
                for (int i = 0; i < recipe.getIngredients().size(); i++)
                    grid[i / width * 3 + i % width] = recipe.getIngredients().get(i).getItems();
                result = output;
                break;
            }
        }
        return new Diagram(result, grid);
    }

    private void item(GuiGraphics g, ItemStack stack, int x, int y, int mx, int my) {
        if (stack.isEmpty()) return;
        g.renderItem(stack, x, y);
        g.renderItemDecorations(font, stack, x, y);
        if (mx >= x && mx < x + 16 && my >= y && my < y + 16) tooltip = stack;
    }
    private int picture(GuiGraphics g, String spec, int x, int mx, int my) {
        if (spec.equals("-")) return 28;
        if (spec.startsWith("img:")) {
            g.blit(texture("necronomicon/" + spec.substring(4)), x, topPos, 0, 0, 256, 256);
            return 100;
        }
        var diagram = diagrams.computeIfAbsent(spec, this::resolve);
        if (diagram.result.isEmpty()) return 28;
        boolean recipe = spec.startsWith("recipe:") && Arrays.stream(diagram.inputs).anyMatch(Objects::nonNull);
        g.blit(texture(recipe ? "necronomicon/crafting" : "necronomicon/item"), x, topPos, 0, 0, 256, 256);
        if (!recipe) {
            item(g, diagram.result, x + 60, topPos + 28, mx, my);
            return 50;
        }
        item(g, diagram.result, x + 93, topPos + 52, mx, my);
        for (int i = 0; i < 9; i++) {
            var alternatives = diagram.inputs[i];
            if (alternatives == null || alternatives.length == 0) continue;
            int choice = (int)((minecraft.level.getGameTime() / 20) % alternatives.length);
            item(g, alternatives[choice], x + 24 + 21 * (i % 3), topPos + 31 + 21 * (i / 3), mx, my);
        }
        return 95;
    }

    private void link(GuiGraphics g, Component text, int x, int y, int width, Runnable action, int mx, int my) {
        Link link = new Link(x, y, width, action);
        boolean hover = link.hit(mx, my);
        if (action != null) links.add(link);
        if (hover && action != null) g.fill(x - 2, y - 1, x + width, y + 11, 0x45aa7930);
        String label = text.getString();
        if (font.width(label) > width) {
            if (hover) hint = text;
            label = font.plainSubstrByWidth(label, width - 7) + "…";
        }
        g.drawString(font, label, x, y, action == null ? 0x7c6c5d : hover ? RED : INK, false);
    }

    private void directory(GuiGraphics g, int mx, int my) {
        var options = group == null ? index.keySet() : index.get(group).keySet();
        int i = 0;
        for (String key : options) {
            var ids = group == null ? index.get(key).values().stream().flatMap(Collection::stream) : index.get(group).get(key).stream();
            boolean open = ids.anyMatch(menu.unlocked::get);
            int x = leftPos + 17 + 118 * (i / 7), y = topPos + 31 + (i % 7) * 18;
            link(g, Component.translatable(open ? key : "necronomicon.locked"), x, y, 105, open ? () -> {
                if (group == null) group = key;
                else if (key.equals("necronomicon.inscribe")) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
                else chapter = key;
                spread = scroll = 0;
            } : null, mx, my);
            i++;
        }
    }
    private List<Integer> pages() { return index.get(group).get(chapter); }
    private record MachineLine(List<ItemStack> inputs, ItemStack output, ItemStack secondary) {}
    private final Map<String, List<MachineLine>> machineTables = new HashMap<>();
    private static final int[] MATERIAL_X = {38, 59, 80, 145, 166};

    private List<MachineLine> loadMachine(String name) {
        var rows = new ArrayList<MachineLine>();
        if (name.equals("materializer")) {
            for (var recipe : MatterRecipes.recipes) {
                var input = new ArrayList<ItemStack>();
                recipe.costs().forEach((item, count) -> input.add(new ItemStack(item, count)));
                rows.add(new MachineLine(input, recipe.output().copy(), ItemStack.EMPTY));
            }
        } else {
            boolean crystal = name.equals("crystallizer");
            var inputs = new ArrayList<>(crystal ? CrystalRecipes.inputs() : Transmutation.inputs());
            inputs.sort(Comparator.comparing(item -> Objects.requireNonNull(BuiltInRegistries.ITEM.getKey(item))));
            for (var input : inputs) {
                var stack = new ItemStack(input);
                if (crystal && stack.is(Items.POTION)) stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER));
                var out = crystal ? CrystalRecipes.get(stack) : Transmutation.get(stack);
                if (out == null) continue;
                rows.add(new MachineLine(List.of(stack), out.first().copy(),
                        out.extra() > 0 ? out.second().copy() : ItemStack.EMPTY));
            }
        }
        return List.copyOf(rows);
    }

    private String machine() {
        if (chapter == null) return null;
        var first = Tome.Pages.ALL.get(pages().get(0)).display();
        return first.startsWith("machine:") ? first.substring(8) : null;
    }
    private int pageCount() {
        var name = machine();
        if (name == null) return pages().size();
        int size = machineTables.computeIfAbsent(name, this::loadMachine).size();
        int perSpread = name.equals("materializer") ? 6 : 12;
        return 2 * Math.max(1, (size + perSpread - 1) / perSpread);
    }
    private void machinePage(GuiGraphics g, String name, int mx, int my) {
        boolean material = name.equals("materializer");
        var entries = machineTables.computeIfAbsent(name, this::loadMachine);
        int count = material ? 6 : 12;
        int start = spread / 2 * count;
        g.blit(texture("necronomicon/" + (material ? "materialization" : "transmutation")), leftPos, topPos, 0, 0, 256, 256);
        if (name.equals("crystallizer")) g.blit(texture("necronomicon/crystallization"), leftPos, topPos, 0, 0, 256, 256);
        for (int i = 0; i < count && start + i < entries.size(); i++) {
            var row = entries.get(start + i);
            int x = leftPos + i / 6 * 123, y = topPos + 28 + i % 6 * 21;
            if (material) {
                for (int part = 0; part < row.inputs.size(); part++)
                    item(g, row.inputs.get(part), leftPos + MATERIAL_X[part], y, mx, my);
                item(g, row.output, leftPos + 210, y, mx, my);
            } else {
                item(g, row.inputs.get(0), x + 18, y, mx, my);
                item(g, row.output, x + 62, y, mx, my);
                item(g, row.secondary, x + (i < 6 ? 95 : 96), y, mx, my);
            }
        }
        g.drawString(font, (spread / 2 + 1) + " / " + pageCount() / 2, leftPos + 104, topPos + 164, RED, false);
        if (spread >= 10) link(g, Component.literal("◀◀"), leftPos + 41, topPos + 164, 24, () -> turn(-10), mx, my);
        if (spread + 10 < pageCount()) link(g, Component.literal("▶▶"), leftPos + 191, topPos + 164, 24, () -> turn(10), mx, my);
    }

    private static final int[] GLYPH_X = {58, 83, 72, 45, 33}, GLYPH_Y = {41, 62, 91, 91, 62};
    private void spell(GuiGraphics g, String key, int mx, int my) {
        var spell = Scroll.Spell.ALL.stream().filter(s -> s.key().equals(key)).findFirst().orElseThrow();
        g.blit(texture("necronomicon/spell"), leftPos, topPos, 0, 0, 256, 256);
        var materials = spell.materials();
        for (int i = 0; i < materials.size(); i++) item(g, offering(materials.get(i)), leftPos + GLYPH_X[i], topPos + GLYPH_Y[i], mx, my);
        int n = spell.quality() + (int)((minecraft.level.getGameTime() / 20) % (Scroll.TYPES.size() - spell.quality()));
        item(g, offering(Scroll.TYPES.get(n)), leftPos + 58, topPos + 66, mx, my);
        link(g, spell.expense(), leftPos + 17, topPos + 125, 105, null, mx, my);
        link(g, spell.type(), leftPos + 17, topPos + 139, 105, null, mx, my);
        var lines = font.split(Component.translatable(key + ".desc"), 105);
        int limit = 128 / font.lineHeight;
        overflow = Math.max(0, lines.size() - limit);
        for (int i = 0; i < limit && i + scroll < lines.size(); i++)
            g.drawString(font, lines.get(i + scroll), leftPos + 135, topPos + 30 + i * font.lineHeight, INK, false);
        g.drawString(font, (spread / 2 + 1) + " / " + pages().size() / 2, leftPos + 104, topPos + 164, RED, false);
    }
    private final Map<String, SiteDiagram> sites = new HashMap<>();
    private record SiteDiagram(int w, int h, int d, List<SiteCell> cells) {}
    private record SiteCell(int x, int y, int z, net.minecraft.world.level.block.state.BlockState state) {}

    private SiteDiagram loadSite(String key) {
        var data = SitePreview.get(key).data();
        var size = data.getList("size", net.minecraft.nbt.Tag.TAG_INT);
        var lookup = minecraft.level.registryAccess().lookupOrThrow(Registries.BLOCK);
        var cells = new ArrayList<SiteCell>();
        var palette = data.getList("palette", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (var raw : data.getList("blocks", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            var entry = (net.minecraft.nbt.CompoundTag)raw;
            var pos = entry.getList("pos", net.minecraft.nbt.Tag.TAG_INT);
            var state = net.minecraft.nbt.NbtUtils.readBlockState(lookup, palette.getCompound(entry.getInt("state")));
            cells.add(new SiteCell(pos.getInt(0), pos.getInt(1), pos.getInt(2), state));
        }
        return new SiteDiagram(size.getInt(0), size.getInt(1), size.getInt(2), cells);
    }
    private void site(GuiGraphics g, String key, int mx, int my) {
        var shape = PowerSite.Shape.valueOf(key.toUpperCase(Locale.ROOT));
        var diagram = sites.computeIfAbsent(key, this::loadSite);
        g.blit(texture("necronomicon/placeofpower"), leftPos, topPos, 0, 0, 256, 256);
        float size = 73F / Math.max(diagram.w, diagram.h);
        int anchorY = shape == PowerSite.Shape.BASIC ? 2 : 0;
        long time = minecraft.level.getGameTime();
        g.flush();
        var pose = g.pose();
        pose.pushPose();
        pose.translate(leftPos + 67, topPos + 79, 120);
        pose.scale(size, -size, size);
        pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(30));
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(45 + (time % 720) * .5F));
        pose.translate(-diagram.w / 2D, -diagram.h / 2D, -diagram.d / 2D);
        for (var part : diagram.cells) {
            pose.pushPose();
            pose.translate(part.x, part.y, part.z);
            boolean anchor = part.x == diagram.w / 2 && part.y == anchorY && part.z == diagram.d / 2;
            var state = anchor && time % 40 < 20 ? Vegetation.block("multiblock").defaultBlockState() : part.state;
            minecraft.getBlockRenderer().renderSingleBlock(state, pose, g.bufferSource(), 15728640,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.popPose();
        g.flush();
        if (mx >= leftPos + 16 && mx < leftPos + 122 && my >= topPos + 30 && my < topPos + 126)
            hint = Component.literal(Component.translatable("ac.structure." + key + ".blocks").getString().replace(";", "\\n"));
        g.drawString(font, diagram.w + " × " + diagram.h + " × " + diagram.d, leftPos + 36, topPos + 139, INK, false);
        int y = topPos + 29;
        for (String stat : List.of("range", "duration", "power")) {
            link(g, Component.translatable("ac.amplifier." + stat).append("  +" + (stat.equals("range") ? shape.bonus : 0)),
                    leftPos + 135, y, 105, null, mx, my);
            y += 11;
        }
        var lines = font.split(Component.translatable("ac.structure." + key + ".description"), 105);
        int limit = 94 / font.lineHeight;
        overflow = Math.max(0, lines.size() - limit);
        for (int i = 0; i < limit && i + scroll < lines.size(); i++)
            g.drawString(font, lines.get(i + scroll), leftPos + 135, y + 3 + font.lineHeight * i, INK, false);
    }

    private final Map<String, ItemStack[]> alternatives = new HashMap<>();
    private static final int[] RING_X = {58, 84, 94, 84, 58, 32, 22, 32};
    private static final int[] RING_Y = {30, 40, 66, 92, 103, 92, 66, 40};

    private ItemStack offering(String key) {
        if (key.equals("-") || key.equals("?")) return ItemStack.EMPTY;
        ItemStack[] choices = alternatives.computeIfAbsent(key, token -> {
            if (token.startsWith("#"))
                return Ingredient.of(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                        ResourceLocation.parse(token.substring(1)))).getItems();
            return Arrays.stream(token.split("\\|")).map(k -> {
                var stack = stack(k.startsWith("*") ? k.substring(1) : k);
                if (stack.is(Items.POTION)) stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER));
                return stack;
            }).toArray(ItemStack[]::new);
        });
        return choices.length == 0 ? ItemStack.EMPTY : choices[(int)((minecraft.level.getGameTime() / 20) % choices.length)];
    }
    private void ritual(GuiGraphics g, Rite rite, int mx, int my) {
        g.blit(texture("necronomicon/ritual"), leftPos, topPos, 0, 0, 256, 256);
        if (!rite.center().equals("-") && !rite.center().equals("?"))
            g.blit(texture("necronomicon/ritual_infusion"), leftPos, topPos, 0, 0, 256, 256);
        boolean conversion = rite.kind().equals("Transformation");
        if (!rite.result().equals("-") && !conversion) {
            g.blit(texture("necronomicon/ritual_creation"), leftPos, topPos, 0, 0, 256, 256);
            item(g, offering(rite.result()), leftPos + 58, topPos + 139, mx, my);
        }
        item(g, offering(rite.center()), leftPos + 58, topPos + 66, mx, my);
        for (int i = 0; i < rite.layout().size(); i++) {
            String key = rite.layout().get(i);
            if (conversion) key += "|" + rite.result();
            item(g, offering(key), leftPos + RING_X[i], topPos + RING_Y[i], mx, my);
        }
        link(g, Component.literal(rite.cost() + " PE"), leftPos + 32, topPos + 124, 79, null, mx, my);
        int right = leftPos + 135;
        String place = switch (rite.dimension()) {
            case "minecraft:overworld" -> "necronomicon.information.overworld";
            case "abyssalcraft:abyssal_wasteland" -> "necronomicon.information.abyssal";
            case "abyssalcraft:dreadlands" -> "necronomicon.information.dreadlands";
            case "abyssalcraft:omothol" -> "necronomicon.information.omothol";
            default -> "necronomicon.anywhere";
        };
        link(g, Component.translatable(place), right, topPos + 30, 105, null, mx, my);
        var lines = font.split(Component.translatable("ac.ritual." + rite.id() + ".desc"), 105);
        int limit = (rite.living() ? 101 : 114) / font.lineHeight;
        overflow = Math.max(0, lines.size() - limit);
        int first = Math.min(scroll, overflow);
        for (int i = 0; i < limit && first + i < lines.size(); i++)
            g.drawString(font, lines.get(first + i), right, topPos + 44 + i * font.lineHeight, INK, false);
        if (rite.living()) link(g, Component.translatable("necronomicon.sacrifice"), right, topPos + 146, 105, null, mx, my);
        if (overflow > 0) g.drawString(font, first < overflow ? "↓" : "↑", right + 101, topPos + 145, RED, false);
        g.drawString(font, (spread / 2 + 1) + " / " + pages().size() / 2, leftPos + 104, topPos + 164, RED, false);
        if (spread >= 10) link(g, Component.literal("◀◀"), leftPos + 38, topPos + 164, 24, () -> turn(-10), mx, my);
        if (spread + 10 < pages().size()) link(g, Component.literal("▶▶"), leftPos + 191, topPos + 164, 24, () -> turn(10), mx, my);
    }

    private void leaf(GuiGraphics g, int side, int mx, int my) {
        int n = spread + side;
        if (n >= pages().size()) return;
        int id = pages().get(n);
        var page = Tome.Pages.ALL.get(id);
        int x = leftPos + 17 + 118 * side;
        boolean open = menu.unlocked.get(id);
        if (open && page.display().startsWith("spell:")) {
            if (side == 0) spell(g, page.text(), mx, my);
            return;
        }
        if (open && page.display().startsWith("site:")) {
            if (side == 0) site(g, page.display().substring(5), mx, my);
            return;
        }
        if (open && page.display().startsWith("rite:")) {
            if (side == 0) ritual(g, Rite.named(page.display().substring(5)), mx, my);
            return;
        }
        int start = open ? picture(g, page.display(), leftPos + 123 * side, mx, my) : 50;
        List<FormattedCharSequence> lines = font.split(Component.translatable(open ? page.text() : "necronomicon.locked"), 105);
        int limit = (162 - start) / font.lineHeight;
        int extra = Math.max(0, lines.size() - limit);
        overflow = Math.max(overflow, extra);
        int offset = Math.min(extra, scroll);
        for (int i = 0; i < limit && i + offset < lines.size(); i++)
            g.drawString(font, lines.get(i + offset), x, topPos + start + i * font.lineHeight, INK, false);
        String number = (offset > 0 ? "↑ " : "") + (n + 1) + (offset < extra ? " ↓" : "");
        g.drawString(font, number, x + 50 - font.width(number) / 2, topPos + 164, RED, false);
    }
    private void back() {
        if (chapter != null) chapter = null;
        else group = null;
        scroll = spread = 0;
    }
    private void turn(int delta) {
        if (chapter == null || spread + delta < 0 || spread + delta >= pageCount()) return;
        spread += delta;
        scroll = 0;
    }
    @Override protected void renderLabels(GuiGraphics g, int x, int y) {}
    @Override protected void renderBg(GuiGraphics g, float tick, int mx, int my) {
        links.clear();
        tooltip = ItemStack.EMPTY;
        hint = null;
        overflow = 0;
        g.blit(cover, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        if (chapter == null) directory(g, mx, my);
        else {
            String machine = machine();
            if (machine != null) machinePage(g, machine, mx, my);
            else {
                leaf(g, 0, mx, my);
                leaf(g, 1, mx, my);
            }
            if (spread > 0) link(g, Component.literal("◀"), leftPos + 20, topPos + 164, 22, () -> turn(-2), mx, my);
            if (spread + 2 < pageCount()) link(g, Component.literal("▶"), leftPos + 222, topPos + 164, 16, () -> turn(2), mx, my);
        }
        var current = chapter == null || machine() != null ? null : Tome.Pages.ALL.get(pages().get(spread));
        String heading = current != null && (current.display().startsWith("rite:") || current.display().startsWith("spell:")) ? current.text()
                : group == null ? "necronomicon.index" : group;
        link(g, Component.translatable(heading), leftPos + 17, topPos + 14, 105,
                group == null ? null : this::back, mx, my);
        link(g, chapter == null ? title : Component.translatable(chapter), leftPos + 135, topPos + 14, 105,
                group == null ? null : () -> { group = chapter = null; scroll = spread = 0; }, mx, my);
    }
    @Override public void render(GuiGraphics g, int mx, int my, float tick) {
        renderBackground(g, mx, my, tick);
        super.render(g, mx, my, tick);
        if (!tooltip.isEmpty()) g.renderTooltip(font, tooltip, mx, my);
        else if (hint != null) g.renderTooltip(font, font.split(hint, 170), mx, my);
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button == 1 && group != null) { back(); return true; }
        if (button == 0) for (Link link : links) if (link.hit(x, y)) { link.click.run(); return true; }
        return true;
    }
    @Override public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (chapter == null || scrollY == 0) return false;
        if (scrollY < 0 && scroll < overflow) scroll = Math.min(overflow, scroll + 3);
        else if (scrollY > 0 && scroll > 0) scroll = Math.max(0, scroll - 3);
        else turn(scrollY < 0 ? 2 : -2);
        return true;
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_BACKSPACE) { back(); return true; }
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) { turn(key == GLFW.GLFW_KEY_LEFT ? -2 : 2); return true; }
        return super.keyPressed(key, scan, mods);
    }
}
