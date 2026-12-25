package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

final class Equipment {
    private record Tool(String kind, String tier) {}
    private record Piece(Outfit material, ArmorItem.Type slot) {}
    private record Route(String kit, ResourceLocation source) {}
    private static final Map<String, Tool> TOOLS = new HashMap<>();
    private static final Map<String, Piece> ARMOR = new HashMap<>();
    private static final Map<String, String[]> KITS = new HashMap<>();
    private static final Map<Route, ResourceLocation> UPGRADES = new HashMap<>();

    static {
        for (String row : Catalog.lines("tools")) {
            String[] v = row.split(" ");
            TOOLS.put(v[0], new Tool(v[1], v[2]));
        }
        for (String row : Catalog.lines("armor")) {
            String[] v = row.split(" ");
            ARMOR.put(v[0], new Piece(Outfit.valueOf(v[1].toUpperCase(Locale.ROOT)), ArmorItem.Type.valueOf(v[2])));
        }
        for (String row : Catalog.lines("kits")) {
            String[] v = row.split(" ");
            KITS.put(v[0], v);
        }
        for (String row : Catalog.lines("upgrades")) {
            String[] v = row.split(" ");
            var key = new Route(v[0], ResourceLocation.parse(v[1]));
            if (!KITS.containsKey(v[0]) || UPGRADES.put(key, ResourceLocation.parse(v[2])) != null)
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

    static Item create(String id, Map<String, Tier> tiers) {
        Piece piece = ARMOR.get(id);
        if (piece != null) return piece.material.create(piece.slot);
        if (isKit(id)) return new Kit(id);
        Tool tool = TOOLS.get(id);
        if (tool == null) return Relics.create(id);
        Tier tier = Objects.requireNonNull(tiers.get(tool.tier));
        ChatFormatting color = switch (tool.tier) {
            case "apick" -> ChatFormatting.DARK_AQUA;
            case "corpick", "ethaxiumpickaxe" -> ChatFormatting.AQUA;
            case "dreadiumpickaxe" -> ChatFormatting.DARK_RED;
            default -> null;
        };
        int bonus = (int) tier.getAttackDamageBonus();
        // 新版工具属性由 ItemAttributeModifiers 组装，保持暗石斧原始固定值 8。
        return switch (tool.kind) {
            case "axe" -> new AxeItem(tier, new Item.Properties().attributes(
                    AxeItem.createAttributes(tier, tool.tier.equals("dpick") ? 8 - bonus : 5, -3))) {
                @Override public Component getName(ItemStack stack) { return colored(super.getName(stack), color); }
            };
            case "hoe" -> new HoeItem(tier, new Item.Properties().attributes(
                    HoeItem.createAttributes(tier, -bonus, bonus - 3))) {
                @Override public Component getName(ItemStack stack) { return colored(super.getName(stack), color); }
            };
            case "shovel" -> new ShovelItem(tier, new Item.Properties().attributes(
                    ShovelItem.createAttributes(tier, 1.5f, -3))) {
                @Override public Component getName(ItemStack stack) { return colored(super.getName(stack), color); }
            };
            case "sword" -> new SwordItem(tier, new Item.Properties().attributes(
                    SwordItem.createAttributes(tier, 3, -2.4f))) {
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
            super(new Properties().stacksTo(16));
            this.id = id;
        }
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            String[] names = KITS.get(id);
            lines.add(Component.translatable("tooltip.abyssalcraft.upgrade", names[1], names[2]));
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
        var target = Objects.requireNonNull(BuiltInRegistries.ITEM.get(result));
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
        event.setCost(cost);
    }
}
