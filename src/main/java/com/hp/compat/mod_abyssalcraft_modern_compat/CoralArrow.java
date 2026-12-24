package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

final class CoralArrow extends AbstractArrow {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Catalog.NS);
    static final RegistryObject<EntityType<CoralArrow>> TYPE = TYPES.register("coraliumarrow",
            () -> EntityType.Builder.<CoralArrow>of(CoralArrow::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).clientTrackingRange(4).updateInterval(10).build(Catalog.PREFIX + "coraliumarrow"));

    static void register(IEventBus bus) { TYPES.register(bus); }
    private CoralArrow(EntityType<? extends CoralArrow> type, Level level) { super(type, level); }
    private CoralArrow(Player player, Level level) { super(TYPE.get(), player, level); }

    @Override protected ItemStack getPickupItem() { return new ItemStack(Items.ARROW); }
    @Override protected float getWaterInertia() { return 0.6F; }
    @Override protected void doPostHurtEffects(LivingEntity victim) {
        super.doPostHurtEffects(victim);
        if (!level().isClientSide && !Afflictions.CORAL.get().immune(victim))
            victim.addEffect(new MobEffectInstance(Afflictions.CORAL.get(), 100));
    }

    static final class Longbow extends BowItem {
        Longbow() { super(new Properties().durability(637)); }
        @Override public Component getName(ItemStack stack) { return super.getName(stack).copy().withStyle(ChatFormatting.AQUA); }
        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.corbow.1"));
            lines.add(Component.translatable("tooltip.corbow.2"));
        }
        @Override public boolean isValidRepairItem(ItemStack stack, ItemStack material) {
            return material.is(Materials.items.get("cingot").get()) || super.isValidRepairItem(stack, material);
        }
        @Override public void releaseUsing(ItemStack bow, Level level, LivingEntity owner, int left) {
            if (!(owner instanceof Player player)) return;
            boolean infinite = player.getAbilities().instabuild || EnchantmentHelper.getItemEnchantmentLevel(Enchantments.INFINITY_ARROWS, bow) > 0;
            var ammo = player.getProjectile(bow);
            boolean canShoot = !ammo.isEmpty() || infinite;
            int charge = ForgeEventFactory.onArrowLoose(bow, level, player, getUseDuration(bow) - left, canShoot);
            if (charge < 0 || !canShoot) return;
            float force = getPowerForTime(charge);
            if (force < 0.1F) return;
            if (ammo.isEmpty()) ammo = new ItemStack(Items.ARROW);
            boolean free = infinite && ammo.getItem() instanceof ArrowItem;
            if (!level.isClientSide) {
                var arrow = new CoralArrow(player, level);
                arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 3 * force, 1);
                arrow.setCritArrow(force == 1);
                int power = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.POWER_ARROWS, bow);
                if (power > 0) arrow.setBaseDamage(arrow.getBaseDamage() + power * 0.5 + 0.5);
                arrow.setKnockback(EnchantmentHelper.getItemEnchantmentLevel(Enchantments.PUNCH_ARROWS, bow));
                if (EnchantmentHelper.getItemEnchantmentLevel(Enchantments.FLAMING_ARROWS, bow) > 0) arrow.setSecondsOnFire(100);
                if (free) arrow.pickup = Pickup.CREATIVE_ONLY;
                bow.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(player.getUsedItemHand()));
                level.addFreshEntity(arrow);
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.NEUTRAL,
                    1, 1F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + force * 0.5F);
            if (!free) {
                ammo.shrink(1);
                if (ammo.isEmpty()) player.getInventory().removeItem(ammo);
            }
            player.awardStat(Stats.ITEM_USED.get(this));
        }
    }
}
