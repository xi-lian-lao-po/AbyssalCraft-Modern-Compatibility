package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import static net.minecraft.world.effect.MobEffects.*;

final class Relics {
    record Engraving(String coin, int durability, float experience) {}
    static final Map<String, Engraving> DIES = new LinkedHashMap<>();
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
                Tier blade = new Blade(id.equals("dreadhilt"));
                yield new SwordItem(blade, new Item.Properties().attributes(SwordItem.createAttributes(blade, 3, -2.4F)));
            }
            case "cudgel" -> new Cudgel();
            case "soulreaper" -> new SoulReaper();
            case "interdimensionalcage" -> new DimensionalCage();
            case "configurator" -> new SpiritTablet();
            case "staff" -> new GatekeeperStaff();
            case "eoa" -> new Item(new Item.Properties().stacksTo(1)) {
                @Override public Component getName(ItemStack stack) {
                    return super.getName(stack).copy().withStyle(ChatFormatting.AQUA);
                }
                @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
                    lines.add(Component.translatable("tooltip.eoa"));
                }
            };
            case "corbow" -> new CoralArrow.Longbow();
            case "oc" -> new Catalyst();
            case "transmutationgem" -> new Gem();
            case "gatekeeperessence" -> new Item(new Item.Properties()) {
                @Override public Component getName(ItemStack stack) {
                    return super.getName(stack).copy().withStyle(ChatFormatting.BLUE);
                }
                @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
                    lines.add(Component.translatable("tooltip.gatekeeperessence.1"));
                    lines.add(Component.translatable("tooltip.gatekeeperessence.2"));
                }
            };
            default -> Provisions.create(id);
        };
    }

    private record Blade(boolean hilt) implements Tier {
        @Override public int getUses() { return hilt ? 200 : 1000; }
        @Override public float getSpeed() { return 1; }
        @Override public float getAttackDamageBonus() { return hilt ? 1 : 11; }
        @Override public TagKey<Block> getIncorrectBlocksForDrops() { return BlockTags.INCORRECT_FOR_WOODEN_TOOL; }
        @Override public int getEnchantmentValue() { return hilt ? 0 : 14; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(Materials.items.get("crystal_dreadium").get()); }
    }

    private static final class Die extends Item {
        Die(Engraving die) { super(new Properties().durability(die.durability()).setNoRepair()); }
        @Override public int getMaxStackSize(ItemStack stack) { return stack.getDamageValue() == 0 ? 64 : 1; }
        @Override public boolean isBookEnchantable(ItemStack stack, ItemStack book) { return false; }
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.literal((stack.getMaxDamage() - stack.getDamageValue()) + "/" + stack.getMaxDamage()));
        }
    }

    private static final class Gem extends Item {
        Gem() { super(new Properties().durability(10).setNoRepair()); }
        @Override public boolean hasCraftingRemainingItem(ItemStack stack) { return stack.getDamageValue() < stack.getMaxDamage(); }
        @Override public ItemStack getCraftingRemainingItem(ItemStack stack) {
            if (!hasCraftingRemainingItem(stack)) return ItemStack.EMPTY;
            var result = stack.copyWithCount(1);
            result.setDamageValue(stack.getDamageValue() + 1);
            return result;
        }
        @Override public boolean isBookEnchantable(ItemStack stack, ItemStack book) { return false; }
        @Override public boolean isFoil(ItemStack stack) { return true; }
        @Override public Component getName(ItemStack stack) { return super.getName(stack).copy().withStyle(ChatFormatting.AQUA); }
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.corb"));
            if (!flag.isAdvanced()) lines.add(Component.literal((stack.getMaxDamage() - stack.getDamageValue()) + "/" + stack.getMaxDamage()));
        }
    }

    private static final class Catalyst extends Item {
        Catalyst() { super(new Properties()); }
        @Override public boolean isFoil(ItemStack stack) { return true; }
        @Override public Component getName(ItemStack stack) { return super.getName(stack).copy().withStyle(ChatFormatting.DARK_RED); }
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.oc"));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (!level.isClientSide && Knowledge.catalyst(player)) {
                for (var effect : List.of(DAMAGE_BOOST, NIGHT_VISION, INVISIBILITY, REGENERATION, MOVEMENT_SPEED,
                        DAMAGE_RESISTANCE, FIRE_RESISTANCE, WATER_BREATHING, JUMP, DIG_SPEED, GLOWING))
                    player.addEffect(new MobEffectInstance(effect, 600, 6, false, false));
                stack.shrink(1);
            }
            return InteractionResultHolder.pass(stack);
        }
    }
}
