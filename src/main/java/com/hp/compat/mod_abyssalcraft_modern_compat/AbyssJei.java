package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.transfer.IRecipeTransferContext;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.RecipeTransferResult;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import static mezz.jei.api.recipe.RecipeIngredientRole.*;

@JeiPlugin
public final class AbyssJei implements IModPlugin {
    private enum Kind {
        TRANSMUTATION("transmutator"), CRYSTALLIZATION("crystallizer"),
        FUEL_TRANSMUTATION("transmutator"), FUEL_CRYSTALLIZATION("crystallizer"),
        ENGRAVING("engraver"), MATERIALIZATION("materializer"), UPGRADE("minecraft:anvil"),
        RENDING("drainstaff"), CREATIONRITUAL("necronomicon"), TRANSFORMATIONRITUAL("necronomicon"), RITUAL("necronomicon");

        final String icon, path;
        final IRecipeType<Row> type;
        Kind(String icon) {
            this.icon = icon;
            path = name().toLowerCase(Locale.ROOT).replace('_', '.');
            type = IRecipeType.create(Catalog.NS, path, Row.class);
        }
        boolean ritual() { return icon.equals("necronomicon"); }
        int height() { return ritual() ? 108 : this == RENDING ? 68 : this == MATERIALIZATION ? 54 : 42; }
    }

    private record Cell(RecipeIngredientRole role, int x, int y, List<ItemStack> choices) {}
    private static final class Row {
        final List<Cell> slots = new ArrayList<>();
        final List<Component> lines = new ArrayList<>();
        MatterRecipes.Recipe material;
        Rite rite;
        void slot(RecipeIngredientRole role, int x, int y, ItemStack stack) {
            if (!stack.isEmpty()) slots.add(new Cell(role, x, y, List.of(stack)));
        }
        void group(RecipeIngredientRole role, int x, int y, List<ItemStack> stacks) {
            if (!stacks.isEmpty()) slots.add(new Cell(role, x, y, stacks));
        }
    }
    private static ItemStack stack(String name) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(name.contains(":") ? name : Catalog.PREFIX + name)));
    }
    private static List<ItemStack> offering(String token) {
        if (token.equals("-") || token.equals("?")) return List.of();
        var options = new ArrayList<ItemStack>();
        for (var key : token.split("\\|")) {
            if (key.startsWith("#")) {
                var tag = TagKey.create(Registries.ITEM, Identifier.parse(key.substring(1)));
                BuiltInRegistries.ITEM.getTagOrEmpty(tag).forEach(holder -> options.add(new ItemStack(holder.value())));
            } else {
                var item = stack(key.startsWith("*") ? key.substring(1) : key);
                if (item.is(Items.POTION)) item.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER));
                if (!item.isEmpty()) options.add(item);
            }
        }
        return options;
    }
    @Override public Identifier getPluginUid() { return Identifier.fromNamespaceAndPath(Compat.MOD_ID, "jei"); }
    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        var helper = registration.getJeiHelpers().getGuiHelper();
        for (var kind : Kind.values()) registration.addRecipeCategories(new Category(kind, helper));
    }
    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration reg) {
        for (var kind : Kind.values()) {
            if (kind.ritual()) {
                for (String book : Tome.BOOKS) reg.addRecipeCatalyst(stack(book), kind.type);
            } else reg.addRecipeCatalyst(stack(kind.icon), kind.type);
        }
        for (String key : List.of("drainstaff_aw", "drainstaff_dl", "drainstaff_omt", "staff"))
            reg.addRecipeCatalyst(stack(key), Kind.RENDING.type);
        reg.addRecipeCatalyst(Items.CHIPPED_ANVIL, Kind.UPGRADE.type);
        reg.addRecipeCatalyst(Items.DAMAGED_ANVIL, Kind.UPGRADE.type);
    }
    @Override public void registerGuiHandlers(IGuiHandlerRegistration reg) {
        reg.addGuiContainerHandler(ProcessingScreen.class, new IGuiContainerHandler<ProcessingScreen>() {
            @Override public Collection<IGuiClickableArea> getGuiClickableAreas(ProcessingScreen screen, double x, double y) {
                boolean transmute = screen.getMenu().transmute;
                return List.of(IGuiClickableArea.createBasic(78, 32, 28, 23,
                        (transmute ? Kind.TRANSMUTATION : Kind.CRYSTALLIZATION).type,
                        (transmute ? Kind.FUEL_TRANSMUTATION : Kind.FUEL_CRYSTALLIZATION).type));
            }
        });
        reg.addRecipeClickArea(EngraverScreen.class, 78, 32, 28, 23, Kind.ENGRAVING.type);
    }
    @Override public void registerRecipeTransferHandlers(IRecipeTransferRegistration reg) {
        reg.addRecipeTransferHandler(ProcessingMenu.class, Storage.TRANSMUTING.get(), Kind.TRANSMUTATION.type, 0, 1, 3, 36);
        reg.addRecipeTransferHandler(ProcessingMenu.class, Storage.TRANSMUTING.get(), Kind.FUEL_TRANSMUTATION.type, 1, 1, 3, 36);
        reg.addRecipeTransferHandler(ProcessingMenu.class, Storage.CRYSTALLIZING.get(), Kind.CRYSTALLIZATION.type, 0, 1, 4, 36);
        reg.addRecipeTransferHandler(ProcessingMenu.class, Storage.CRYSTALLIZING.get(), Kind.FUEL_CRYSTALLIZATION.type, 1, 1, 4, 36);
        reg.addRecipeTransferHandler(EngraverMenu.class, Storage.ENGRAVING.get(), Kind.ENGRAVING.type, 0, 2, 3, 36);
        reg.addRecipeTransferHandler(new BagTransfer(reg.getTransferHelper()), Kind.MATERIALIZATION.type);
    }

    private static final class BagTransfer implements IRecipeTransferHandler<MatterMenu, Row> {
        final IRecipeTransferHandlerHelper helper;
        final IRecipeTransferHandler<MatterMenu, Row> delegate;
        BagTransfer(IRecipeTransferHandlerHelper helper) {
            this.helper = helper;
            delegate = helper.createUnregisteredRecipeTransferHandler(helper.createBasicRecipeTransferInfo(
                    MatterMenu.class, Storage.MATERIALIZING.get(), Kind.MATERIALIZATION.type, 0, 1, 20, 36));
        }
        @Override public Class<? extends MatterMenu> getContainerClass() { return MatterMenu.class; }
        @Override public Optional<MenuType<MatterMenu>> getMenuType() { return Optional.of(Storage.MATERIALIZING.get()); }
        @Override public IRecipeType<Row> getRecipeType() { return Kind.MATERIALIZATION.type; }
        // JEI 29.53 保留旧入口作为必实现方法，新入口则将操作结果交回原传输上下文。
        @Override @SuppressWarnings("removal")
        public IRecipeTransferError transferRecipe(MatterMenu menu, Row row, IRecipeSlotsView view,
                                                   Player player, boolean max, boolean apply) {
            return move(menu, row, view, player, apply, null);
        }
        @Override public IRecipeTransferError transferRecipe(IRecipeTransferContext<Row, MatterMenu> context, boolean apply) {
            return move(context.getContainer(), context.getRecipe(), context.getRecipeSlots(), context.getPlayer(), apply, context);
        }
        @SuppressWarnings("removal")
        private IRecipeTransferError move(MatterMenu menu, Row row, IRecipeSlotsView view, Player player, boolean apply,
                                          IRecipeTransferContext<Row, MatterMenu> context) {
            if (!MatterRecipes.make(player.registryAccess(), menu.getSlot(0).getItem(), row.material, 1, true).isEmpty()) {
                if (apply && context != null) context.completeRecipeTransfer(RecipeTransferResult.SUCCESS);
                return null;
            }
            var input = view.getSlotViews(INPUT);
            if (input.isEmpty()) return helper.createInternalError();
            var valid = new ArrayList<ItemStack>();
            for (int i = 20; i < 56; i++) {
                var bag = menu.getSlot(i).getItem();
                if (bag.getItem() instanceof CrystalBag && !MatterRecipes.make(player.registryAccess(), bag, row.material, 1, true).isEmpty())
                    valid.add(bag.copy());
            }
            if (valid.isEmpty()) return helper.createUserErrorWithTooltip(Component.translatable("gui.acjei.bag"));
            var single = helper.copyWithIngredients(input.get(0), valid);
            var bags = helper.createRecipeSlotsView(List.of(single));
            if (context != null) return helper.transferRecipeWithInputAlternatives(delegate, context, List.of(bags), apply);
            return delegate.transferRecipe(menu, row, bags, player, false, apply);
        }
    }

    @Override public void onRuntimeAvailable(IJeiRuntime runtime) {
        var hidden = new ArrayList<ItemStack>();
        for (var entry : Materials.items.entrySet()) {
            String id = entry.getKey();
            if (!ModuleOption.visible(id) || id.equals("multiblock") || Catalog.FLAMES.contains(id)
                    || id.equals("engraver_on") || id.equals("ritualaltar") || id.equals("ritualpedestal"))
                hidden.add(new ItemStack(entry.getValue().get()));
        }
        runtime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, hidden);
    }

    @Override public void registerRecipes(IRecipeRegistration registration) {
        var tables = new EnumMap<Kind, List<Row>>(Kind.class);
        for (Kind kind : Kind.values()) tables.put(kind, new ArrayList<>());
        for (boolean crystal : new boolean[]{false, true}) {
            var inputs = new ArrayList<>(crystal ? CrystalRecipes.inputs() : Transmutation.inputs());
            inputs.sort(Comparator.comparing(BuiltInRegistries.ITEM::getKey));
            for (var item : inputs) {
                var input = new ItemStack(item);
                if (crystal && input.is(Items.POTION)) input.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER));
                var output = crystal ? CrystalRecipes.get(input) : Transmutation.get(input);
                if (output == null) continue;
                var row = new Row();
                row.slot(INPUT, 20, 4, input);
                row.slot(OUTPUT, 100, 4, output.first().copy());
                if (output.extra() > 0) row.slot(OUTPUT, 122, 4, output.second().copy());
                row.lines.add(Component.literal(output.experience() + " XP"));
                tables.get(crystal ? Kind.CRYSTALLIZATION : Kind.TRANSMUTATION).add(row);
            }
            var fuels = new LinkedHashSet<Item>();
            for (var line : Catalog.lines(crystal ? "crystallizer_fuels" : "transmutator_fuels"))
                fuels.add(stack(line.split(" ")[0]).getItem());
            if (crystal && !ModuleOption.enabled("crystalRework"))
                BuiltInRegistries.ITEM.getTagOrEmpty(CrystalBag.ACCEPTED).forEach(holder -> fuels.add(holder.value()));
            if (crystal && !ModuleOption.enabled("crystalRework")) fuels.addAll(CompatMessages.crystals);
            if (!crystal) fuels.add(stack("cwater").getItem());
            for (var item : fuels) {
                var stack = new ItemStack(item);
                int ticks = crystal ? CrystalRecipes.fuel(stack) : Transmutation.fuel(stack);
                if (ticks <= 0) continue;
                var row = new Row();
                row.slot(INPUT, 20, 4, stack);
                row.slot(CRAFTING_STATION, 100, 4, stack(crystal ? "crystallizer" : "transmutator"));
                row.lines.add(Component.translatable("gui.acjei.burn", ticks));
                tables.get(crystal ? Kind.FUEL_CRYSTALLIZATION : Kind.FUEL_TRANSMUTATION).add(row);
            }
        }
        for (var pair : Relics.DIES.entrySet()) {
            var die = pair.getValue();
            var row = new Row();
            if (die.coin().equals("coin")) row.group(INPUT, 15, 4, Relics.DIES.values().stream()
                    .filter(other -> !other.coin().equals("coin")).map(other -> stack(other.coin())).toList());
            else row.slot(INPUT, 15, 4, stack("coin"));
            row.slot(INPUT, 40, 4, stack(pair.getKey()));
            row.slot(OUTPUT, 108, 4, stack(die.coin()));
            row.lines.add(Component.literal(die.experience() + " XP"));
            tables.get(Kind.ENGRAVING).add(row);
        }
        if (ModuleOption.enabled("upgradeKits")) for (var line : Catalog.lines("upgrades")) {
            var fields = line.split(" ");
            var row = new Row();
            row.slot(INPUT, 15, 4, stack(fields[1]));
            row.slot(INPUT, 40, 4, stack(fields[0]));
            row.slot(OUTPUT, 108, 4, stack(fields[2]));
            tables.get(Kind.UPGRADE).add(row);
        }
        for (var recipe : MatterRecipes.recipes) {
            var row = new Row();
            row.material = recipe;
            int x = 6;
            for (var cost : recipe.costs().entrySet()) {
                row.slot(INPUT, x, 4, new ItemStack(cost.getKey(), cost.getValue()));
                x += 21;
            }
            row.slot(OUTPUT, 132, 4, recipe.output().copy());
            row.group(CRAFTING_STATION, 6, 30, List.of("small", "medium", "large", "huge").stream()
                    .map(size -> stack("crystalbag_" + size)).toList());
            tables.get(Kind.MATERIALIZATION).add(row);
        }
        for (var channel : RendingStaff.Channel.values()) {
            var row = new Row();
            var eggs = new ArrayList<ItemStack>();
            var tag = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Catalog.NS, channel.kind));
            for (var mob : BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(tag)) {
                SpawnEggItem.byId(mob.value()).map(Holder::value).ifPresent(item -> eggs.add(new ItemStack(item)));
            }
            row.group(CRAFTING_STATION, 15, 4, eggs);
            row.slot(OUTPUT, 108, 4, channel.reward());
            row.lines.add(Component.translatable(channel.translation).append(" × " + channel.capacity()));
            row.lines.add(place(channel.dimension));
            tables.get(Kind.RENDING).add(row);
        }
        for (var rite : Rite.ALL) {
            if (!rite.enabled() || rite.kind().equals("House")) continue;
            Kind kind = switch (rite.kind()) {
                case "Infusion", "Creation" -> Kind.CREATIONRITUAL;
                case "Transformation" -> Kind.TRANSFORMATIONRITUAL;
                default -> Kind.RITUAL;
            };
            var row = new Row();
            row.rite = rite;
            int[] x = {38, 63, 72, 63, 38, 13, 4, 13}, y = {4, 14, 38, 62, 72, 62, 38, 14};
            for (int i = 0; i < rite.layout().size(); i++)
                row.group(INPUT, x[i], y[i], offering(rite.layout().get(i)));
            row.group(INPUT, 38, 38, offering(rite.center()));
            if (!rite.result().equals("-")) {
                var product = stack(rite.result());
                if (kind == Kind.TRANSFORMATIONRITUAL) product.setCount(rite.layout().size());
                row.slot(OUTPUT, 125, 38, product);
            }
            row.slot(CRAFTING_STATION, 101, 38, stack(Tome.BOOKS.get(rite.tier())));
            row.lines.add(Component.translatable("ac.ritual." + rite.id()));
            row.lines.add(place(rite.dimension()));
            row.lines.add(Component.literal(rite.cost() + " PE"));
            if (rite.living()) row.lines.add(Component.translatable("necronomicon.sacrifice"));
            tables.get(kind).add(row);
        }
        tables.forEach((kind, rows) -> registration.addRecipes(kind.type, rows));
    }
    private static Component place(String id) {
        return Component.translatable(switch (id) {
            case "minecraft:overworld" -> "necronomicon.information.overworld";
            case "abyssalcraft:abyssal_wasteland" -> "necronomicon.information.abyssal";
            case "abyssalcraft:dreadlands" -> "necronomicon.information.dreadlands";
            case "abyssalcraft:omothol" -> "necronomicon.information.omothol";
            default -> "necronomicon.anywhere";
        });
    }

    private static final class Category implements IRecipeCategory<Row> {
        final Kind kind;
        final IDrawable icon;
        Category(Kind kind, IGuiHelper helper) {
            this.kind = kind;
            icon = helper.createDrawableItemStack(stack(kind.icon));
        }
        @Override public IRecipeType<Row> getRecipeType() { return kind.type; }
        @Override public Component getTitle() { return Component.translatable("gui.acjei." + kind.path); }
        @Override public int getWidth() { return 158; }
        @Override public int getHeight() { return kind.height(); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public void setRecipe(IRecipeLayoutBuilder builder, Row row, IFocusGroup focuses) {
            for (var cell : row.slots) builder.addSlot(cell.role, cell.x, cell.y)
                    .setStandardSlotBackground().addItemStacks(cell.choices);
        }
        @Override public void draw(Row row, IRecipeSlotsView view, GuiGraphicsExtractor g, double mouseX, double mouseY) {
            var font = Minecraft.getInstance().font;
            if (row.rite != null) {
                var title = row.lines.get(0);
                g.text(font, font.plainSubstrByWidth(title.getString(), 154), 2, 96, 0xFF463249, false);
                for (int i = 1; i < row.lines.size(); i++) {
                    int y = i == 1 ? 5 : i == 2 ? 22 : 65;
                    int line = 0;
                    for (var text : font.split(row.lines.get(i), 63)) {
                        if (line == 2) break;
                        g.text(font, text, 94, y + line++ * 9, i == 3 ? 0xFF9E1919 : 0xFF393039, false);
                    }
                }
                if (row.rite.center().equals("?")) g.text(font, "?", 43, 42, 0xFF463249, false);
                return;
            }
            g.text(font, "→", row.material == null ? 73 : 112, 8, 0xFF54405E, false);
            for (int i = 0; i < row.lines.size(); i++) g.text(font, row.lines.get(i), 8, 27 + i * 12, 0xFF3B3346, false);
            if (row.material != null) g.text(font, Component.translatable("gui.acjei.inbag"), 30, 34, 0xFF3B3346, false);
        }
        @Override public void getTooltip(ITooltipBuilder tooltip, Row row, IRecipeSlotsView view, double mx, double my) {
            if (row.rite == null || my < 91 && mx < 92) return;
            tooltip.addAll(row.lines);
            tooltip.add(Component.translatable("ac.ritual." + row.rite.id() + ".desc"));
        }
    }
}
