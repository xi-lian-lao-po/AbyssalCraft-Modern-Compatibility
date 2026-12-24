package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.entity.PartEntity;

final class RendingStaff extends Item {
    private final int tier;
    RendingStaff(int tier) {
        super(new Properties().stacksTo(1));
        this.tier = tier;
    }

    enum Channel {
        ABYSSAL("Abyssal", "abyssal_wasteland", "coralium_carriers", "essence_abyssalwasteland"),
        DREAD("Dread", "dreadlands", "dread_carriers", "essence_dreadlands"),
        OMOTHOL("Omothol", "omothol", "omothol_entities", "essence_omothol"),
        SHADOW("Shadow", "", "shadow_entities", "shadowgem");

        final String key, translation, dimension, kind, output;
        Channel(String name, String dimension, String kind, String output) {
            key = "energy" + name;
            translation = "tooltip.drainstaff.energy." + name.toLowerCase(Locale.ROOT);
            this.dimension = Catalog.PREFIX + dimension;
            this.kind = kind;
            this.output = output;
        }

        int capacity() { return this == SHADOW ? 200 : 100; }
        int energy(ItemStack stack) { return stack.hasTag() ? stack.getTag().getInt(key) : 0; }
        ItemStack reward() { return Materials.items.get(output).get().getDefaultInstance(); }
        boolean matches(LivingEntity mob) {
            boolean shadow = mob.getMobType() == EnchantmentsAC.SHADOW || Afflictions.listed(mob, "shadow_entities");
            if (this == SHADOW) return shadow;
            return (this != OMOTHOL || !shadow) && mob.level().dimension().location().toString().equals(dimension)
                    && Afflictions.listed(mob, kind);
        }
    }

    int amount(ItemStack stack) {
        return tier + Math.min(3, Math.max(0, stack.getEnchantmentLevel(EnchantmentsAC.SAPPING.get())));
    }
    @Override public int getEnchantmentValue() { return tier * 5; }
    @Override public boolean isEnchantable(ItemStack stack) { return true; }
    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        for (var channel : Channel.values())
            lines.add(Component.translatable(channel.translation).append(": " + channel.energy(stack) + "/" + channel.capacity()));
    }

    private static boolean drain(Player player, Entity hit, ItemStack stack, int amount, Set<Integer> seen) {
        Entity owner = hit instanceof PartEntity<?> part ? part.getParent() : hit;
        if (!(owner instanceof Mob mob) || !mob.isAlive() || mob.getType().is(Tags.EntityTypes.BOSSES)
                || !seen.add(mob.getId())) return false;
        boolean success = false;
        for (Channel channel : Channel.values()) {
            if (!channel.matches(mob)) continue;
            if (!success && !hit.hurt(player.damageSources().playerAttack(player), amount)) return false;
            success = true;
            stack.getOrCreateTag().putInt(channel.key, channel.energy(stack) + amount);
        }
        return success;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            for (Channel channel : Channel.values()) {
                if (channel.energy(stack) < channel.capacity()) continue;
                stack.getOrCreateTag().putInt(channel.key, 0);
                player.getInventory().placeItemBackInInventory(channel.reward());
            }
            Vec3 eye = player.getEyePosition();
            Vec3 end = player.pick(50, 1, false).getLocation();
            var bounds = player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1);
            var trace = ProjectileUtil.getEntityHitResult(player, eye, end, bounds,
                    e -> !e.isSpectator() && e.isPickable(), eye.distanceToSqr(end));
            if (trace != null) {
                Entity hit = trace.getEntity();
                Set<Integer> seen = new HashSet<>();
                int amount = amount(stack);
                if (drain(player, hit, stack, amount, seen) && stack.getEnchantmentLevel(EnchantmentsAC.MULTI.get()) == 1) {
                    for (Entity other : level.getEntities(hit, hit.getBoundingBox().inflate(3)))
                        drain(player, other, stack, amount, seen);
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
