package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

final class Provisions extends Item {
    private static final Map<String, FoodProperties> FOODS = new HashMap<>();
    private static final Set<String> PLATED = Set.of("mre", "beefp", "porkp", "fishp", "chickenp", "eggp");
    private final String id;
    static {
        for (String row : Catalog.lines("foods")) {
            String[] v = row.split(" ");
            var food = new FoodProperties.Builder().nutrition(Integer.parseInt(v[1])).saturationModifier(Float.parseFloat(v[2]));
            FOODS.put(v[0], food.build());
        }
    }

    private Provisions(String id) {
        super(Materials.itemProps().food(FOODS.get(id)).stacksTo(PLATED.contains(id) ? 4 : 64));
        this.id = id;
    }

    static boolean isFood(String name) { return FOODS.containsKey(name); }
    static Item create(String name) {
        if (name.equals("coralium_antidote") || name.equals("dread_antidote")) return new Antidote(name.equals("dread_antidote"));
        if (name.equals("cloth")) return new Cloth();
        return isFood(name) ? new Provisions(name) : null;
    }

    @Override public ItemStack finishUsingItem(ItemStack stack, Level world, LivingEntity eater) {
        var remaining = super.finishUsingItem(stack, world, eater);
        if (world.isClientSide() || !(eater instanceof Player player)) return remaining;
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
                    if (!Afflictions.coralPlayer(player)) player.addEffect(new MobEffectInstance(Afflictions.CORAL, 600));
                    player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 600));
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
                player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, coral ? 200 : 300));
                player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40));
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 40));
            }
        }
        return remaining;
    }

    private static final class Cloth extends Item {
        Cloth() { super(Materials.itemProps().durability(20)); }
        @Override public @Nullable ItemStackTemplate getCraftingRemainder(ItemInstance instance) {
            ItemStack copy = instance instanceof ItemStack stack ? stack.copyWithCount(1)
                    : ((ItemStackTemplate) instance).create().copyWithCount(1);
            if (copy.getDamageValue() >= copy.getMaxDamage()) return null;
            copy.setDamageValue(copy.getDamageValue() + 1);
            return ItemStackTemplate.fromNonEmptyStack(copy);
        }
        @SuppressWarnings("deprecation")
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            lines.accept(Component.translatable("tooltip.abyssalcraft.cloth", stack.getDamageValue()));
        }
    }
}
