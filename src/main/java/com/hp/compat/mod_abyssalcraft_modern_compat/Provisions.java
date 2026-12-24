package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class Provisions extends Item {
    private static final Map<String, FoodProperties> FOODS = new HashMap<>();
    private static final Set<String> PLATED = Set.of("mre", "beefp", "porkp", "fishp", "chickenp", "eggp");
    private final String id;
    static {
        for (String row : Catalog.lines("foods")) {
            String[] v = row.split(" ");
            var food = new FoodProperties.Builder().nutrition(Integer.parseInt(v[1])).saturationMod(Float.parseFloat(v[2]));
            if (Set.of("antibeef", "antichicken", "antipork", "antiflesh").contains(v[0])) food.meat();
            FOODS.put(v[0], food.build());
        }
    }
    private Provisions(String id) {
        super(new Properties().food(FOODS.get(id)).stacksTo(PLATED.contains(id) ? 4 : 64));
        this.id = id;
    }

    static boolean isFood(String name) { return FOODS.containsKey(name); }
    static Item create(String name) {
        if (name.equals("coralium_antidote") || name.equals("dread_antidote")) return new Antidote();
        if (name.equals("cloth")) return new Cloth();
        return isFood(name) ? new Provisions(name) : null;
    }

    @Override public ItemStack finishUsingItem(ItemStack stack, Level world, LivingEntity eater) {
        var remaining = super.finishUsingItem(stack, world, eater);
        if (world.isClientSide || !(eater instanceof Player player)) return remaining;
        if (PLATED.contains(id)) {
            var plate = new ItemStack(Materials.items.get("dirtyplate").get());
            if (remaining.isEmpty()) return plate;
            player.getInventory().placeItemBackInInventory(plate);
        }
        switch (id) {
            case "antiflesh" -> player.addEffect(new MobEffectInstance(MobEffects.SATURATION, 600, 1));
            case "antispidereye" -> player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 400));
            case "antibeef", "antipork", "antichicken" -> player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 600, 1));
            case "anticorbone", "anticorflesh", "corbone", "corflesh" -> {
                boolean inverse = id.startsWith("anti");
                if (inverse) {
                    player.addEffect(new MobEffectInstance(MobEffects.SATURATION, 600, 1));
                    player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600));
                } else {
                    player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 600, 1));
                    if (!Afflictions.coralPlayer(player)) player.addEffect(new MobEffectInstance(Afflictions.CORAL.get(), 600));
                    player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 600));
                }
                if (id.endsWith("bone")) {
                    var bone = new ItemStack(inverse ? Materials.items.get("antibone").get() : Items.BONE);
                    if (remaining.isEmpty()) return bone;
                    player.getInventory().placeItemBackInInventory(bone);
                }
            }
            case "omotholflesh" -> {
                boolean coral = Afflictions.coralPlayer(player);
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100));
                player.addEffect(new MobEffectInstance(MobEffects.HUNGER, coral ? 300 : 400, 1));
                player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, coral ? 200 : 300));
                player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40));
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 40));
            }
        }
        return remaining;
    }

    private static final class Cloth extends Item {
        Cloth() { super(new Properties().durability(20).setNoRepair()); }
        @Override public boolean hasCraftingRemainingItem(ItemStack stack) {
            return stack.getDamageValue() < stack.getMaxDamage();
        }
        @Override public ItemStack getCraftingRemainingItem(ItemStack stack) {
            if (!hasCraftingRemainingItem(stack)) return ItemStack.EMPTY;
            var copy = stack.copyWithCount(1);
            copy.setDamageValue(stack.getDamageValue() + 1);
            return copy;
        }
        @Override public void appendHoverText(ItemStack stack, Level world, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.abyssalcraft.cloth", stack.getDamageValue()));
        }
    }
}
