package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import static net.minecraft.world.effect.MobEffects.*;

final class Relics {
    record Engraving(String coin, int durability, float experience) {}
    static final Map<String, Engraving> DIES = new LinkedHashMap<>();
    private static final TagKey<Item> DREADIUM_REPAIR = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(Catalog.NS, "repair/crystal_dreadium"));
    static {
        for (String row : Catalog.lines("engravings")) {
            String[] v = row.split(" ");
            DIES.put(v[0], new Engraving(v[1], Integer.parseInt(v[2]), Float.parseFloat(v[3])));
        }
    }

    static Item create(String id) {
        if (DIES.containsKey(id)) return new Die(DIES.get(id));
        return switch (id) {
            case "dreadhilt", "dreadkatana" -> {
                boolean hilt = id.equals("dreadhilt");
                // 26.1.2 的 Enchantable 要求附魔值为正数，dreadhilt 构造后清空 ENCHANTABLE 组件以保留不可附魔语义。
                ToolMaterial blade = new ToolMaterial(BlockTags.INCORRECT_FOR_WOODEN_TOOL,
                        hilt ? 200 : 1000, 1F, hilt ? 1F : 11F, hilt ? 1 : 14, DREADIUM_REPAIR);
                var props = Materials.itemProps().sword(blade, 3F, -2.4F);
                if (hilt) props.component(DataComponents.ENCHANTABLE, null);
                yield new Item(props);
            }
            case "cudgel" -> new Cudgel();
            case "soulreaper" -> new SoulReaper();
            case "interdimensionalcage" -> new DimensionalCage();
            case "configurator" -> new SpiritTablet();
            case "staff" -> new GatekeeperStaff();
            case "eoa" -> new Item(Materials.itemProps().stacksTo(1)) {
                @Override public Component getName(ItemStack stack) {
                    return super.getName(stack).copy().withStyle(ChatFormatting.AQUA);
                }
                @SuppressWarnings("deprecation")
                @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
                    lines.accept(Component.translatable("tooltip.eoa"));
                }
            };
            case "corbow" -> new CoralArrow.Longbow();
            case "oc" -> new Catalyst();
            case "transmutationgem" -> new Gem();
            case "gatekeeperessence" -> new Item(Materials.itemProps()) {
                @Override public Component getName(ItemStack stack) {
                    return super.getName(stack).copy().withStyle(ChatFormatting.BLUE);
                }
                @SuppressWarnings("deprecation")
                @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
                    lines.accept(Component.translatable("tooltip.gatekeeperessence.1"));
                    lines.accept(Component.translatable("tooltip.gatekeeperessence.2"));
                }
            };
            default -> Provisions.create(id);
        };
    }

    private static final class Die extends Item {
        Die(Engraving die) { super(Materials.itemProps().durability(die.durability())); }
        @Override public int getMaxStackSize(ItemStack stack) { return stack.getDamageValue() == 0 ? 64 : 1; }
        @Override public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) { return false; }
        @Override public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) { return false; }
        @SuppressWarnings("deprecation")
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            lines.accept(Component.literal((stack.getMaxDamage() - stack.getDamageValue()) + "/" + stack.getMaxDamage()));
        }
    }

    private static final class Gem extends Item {
        Gem() { super(Materials.itemProps().durability(10)); }
        @Override public @Nullable ItemStackTemplate getCraftingRemainder(ItemInstance instance) {
            ItemStack result = instance instanceof ItemStack stack ? stack.copyWithCount(1)
                    : ((ItemStackTemplate) instance).create().copyWithCount(1);
            if (result.getDamageValue() >= result.getMaxDamage()) return null;
            result.setDamageValue(result.getDamageValue() + 1);
            return ItemStackTemplate.fromNonEmptyStack(result);
        }
        @Override public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) { return false; }
        @Override public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) { return false; }
        @Override public boolean isFoil(ItemStack stack) { return true; }
        @Override public Component getName(ItemStack stack) { return super.getName(stack).copy().withStyle(ChatFormatting.AQUA); }
        @SuppressWarnings("deprecation")
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            lines.accept(Component.translatable("tooltip.corb"));
            if (!flag.isAdvanced()) lines.accept(Component.literal((stack.getMaxDamage() - stack.getDamageValue()) + "/" + stack.getMaxDamage()));
        }
    }

    private static final class Catalyst extends Item {
        Catalyst() { super(Materials.itemProps()); }
        @Override public boolean isFoil(ItemStack stack) { return true; }
        @Override public Component getName(ItemStack stack) { return super.getName(stack).copy().withStyle(ChatFormatting.DARK_RED); }
        @SuppressWarnings("deprecation")
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            lines.accept(Component.translatable("tooltip.oc"));
        }
        @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (!level.isClientSide() && Knowledge.catalyst(player)) {
                for (var effect : List.of(STRENGTH, NIGHT_VISION, INVISIBILITY, REGENERATION, SPEED,
                        RESISTANCE, FIRE_RESISTANCE, WATER_BREATHING, JUMP_BOOST, HASTE, GLOWING))
                    player.addEffect(new MobEffectInstance(effect, 600, 6, false, false));
                stack.shrink(1);
            }
            return InteractionResult.PASS;
        }
    }
}
