package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.equipment.ArmorType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

final class Equipment {
    private record Tool(String kind, String tier) {}
    private record Piece(Outfit material, ArmorType slot) {}
    private record Route(String kit, Identifier source) {}
    private static final Map<String, Tool> TOOLS = new HashMap<>();
    private static final Map<String, Piece> ARMOR = new HashMap<>();
    private static final Map<String, String[]> KITS = new HashMap<>();
    private static final Map<Route, Identifier> UPGRADES = new HashMap<>();

    static {
        for (String row : Catalog.lines("tools")) {
            String[] v = row.split(" ");
            TOOLS.put(v[0], new Tool(v[1], v[2]));
        }
        for (String row : Catalog.lines("armor")) {
            String[] v = row.split(" ");
            ARMOR.put(v[0], new Piece(Outfit.valueOf(v[1].toUpperCase(Locale.ROOT)), ArmorType.valueOf(v[2])));
        }
        for (String row : Catalog.lines("kits")) {
            String[] v = row.split(" ");
            KITS.put(v[0], v);
        }
        for (String row : Catalog.lines("upgrades")) {
            String[] v = row.split(" ");
            var key = new Route(v[0], Identifier.parse(v[1]));
            if (!KITS.containsKey(v[0]) || UPGRADES.put(key, Identifier.parse(v[2])) != null)
                throw new IllegalArgumentException("Invalid upgrade: " + row);
        }
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(Equipment::upgrade);
        NeoForge.EVENT_BUS.addListener(Outfit::onHurt);
    }

    static boolean isKit(String name) { return KITS.containsKey(name); }

    static String group(String name) {
        if (ARMOR.containsKey(name) || name.equals("soulreaper") || name.equals("cudgel") || name.equals("dreadkatana") || name.equals("dreadhilt") || name.equals("corbow")) return "acctools";
        if (name.endsWith("coin") || name.startsWith("engraving_")) return "accoins";
        if (name.equals("configurator") || name.equals("staff") || name.equals("interdimensionalcage") || name.startsWith("drainstaff") || name.equals("transmutationgem")) return "actools";
        Tool tool = TOOLS.get(name);
        if (tool != null) return tool.kind.equals("sword") ? "acctools" : "actools";
        return Provisions.isFood(name) ? "acfood" : "acitems";
    }

    static Item create(String id, Map<String, ToolMaterial> tiers) {
        Piece piece = ARMOR.get(id);
        if (piece != null) return piece.material.create(piece.slot);
        if (isKit(id)) return new Kit(id);
        Tool tool = TOOLS.get(id);
        if (tool == null) return Relics.create(id);
        ToolMaterial tier = Objects.requireNonNull(tiers.get(tool.tier));
        ChatFormatting color = switch (tool.tier) {
            case "apick" -> ChatFormatting.DARK_AQUA;
            case "corpick", "ethaxiumpickaxe" -> ChatFormatting.AQUA;
            case "dreadiumpickaxe" -> ChatFormatting.DARK_RED;
            default -> null;
        };
        int bonus = (int) tier.attackDamageBonus();
        // 26.1.2 工具属性由 ToolMaterial 与对应构造器组装，保持暗石斧原始固定值 8。
        return switch (tool.kind) {
            case "axe" -> new AxeItem(tier, tool.tier.equals("dpick") ? 8 - bonus : 5, -3, Materials.itemProps()) {
                @Override public Component getName(ItemStack stack) { return colored(super.getName(stack), color); }
            };
            case "hoe" -> new HoeItem(tier, -bonus, bonus - 3, Materials.itemProps()) {
                @Override public Component getName(ItemStack stack) { return colored(super.getName(stack), color); }
            };
            case "shovel" -> new ShovelItem(tier, 1.5f, -3, Materials.itemProps()) {
                @Override public Component getName(ItemStack stack) { return colored(super.getName(stack), color); }
            };
            case "sword" -> new Item(Materials.itemProps().sword(tier, 3, -2.4f)) {
                @Override public Component getName(ItemStack stack) { return colored(super.getName(stack), color); }
            };
            default -> throw new IllegalArgumentException("Unknown tool: " + id);
        };
    }

    private static Component colored(Component name, ChatFormatting color) {
        return color == null ? name : name.copy().withStyle(color);
    }

    private static final class Kit extends Item {
        private final String id;
        Kit(String id) {
            super(Materials.itemProps().stacksTo(16));
            this.id = id;
        }
        @SuppressWarnings("deprecation")
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
            String[] names = KITS.get(id);
            out.accept(Component.translatable("tooltip.abyssalcraft.upgrade", names[1], names[2]));
        }
    }

    private static void upgrade(AnvilUpdateEvent event) {
        if (event.getRight().is(Items.ENCHANTED_BOOK) && EnchantmentHelper.getEnchantmentsForCrafting(event.getRight())
                .keySet().stream().anyMatch(EnchantmentsAC::infusion)) {
            event.setCanceled(true);
            return;
        }
        if (!(event.getRight().getItem() instanceof Kit kit) || !ModuleOption.enabled("upgradeKits")) return;
        var input = event.getLeft();
        if (input.isEmpty() || input.getMaxDamage() <= 0) return;
        var result = UPGRADES.get(new Route(kit.id, BuiltInRegistries.ITEM.getKey(input.getItem())));
        if (result == null) return;
        var target = Objects.requireNonNull(BuiltInRegistries.ITEM.getValue(result));
        var output = new ItemStack(target, input.getCount());
        long left = input.getMaxDamage() - input.getDamageValue();
        int cost = Math.max(1, 10 - (int) (10L * left / input.getMaxDamage()));
        String name = event.getName();
        if (name == null || name.isEmpty()) {
            if (input.has(DataComponents.CUSTOM_NAME)) cost++;
        } else if (!name.equals(input.getHoverName().getString())) {
            cost++;
            output.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        }
        var enchantments = EnchantmentHelper.getEnchantmentsForCrafting(input);
        for (var entry : enchantments.entrySet()) cost += entry.getIntValue();
        EnchantmentHelper.setEnchantments(output, enchantments);
        StackData.copyCustomData(input, output);
        event.setOutput(output);
        event.setMaterialCost(1);
        event.setXpCost(cost);
    }
}
