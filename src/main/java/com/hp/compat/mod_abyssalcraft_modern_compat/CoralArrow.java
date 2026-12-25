package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class CoralArrow extends AbstractArrow {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Catalog.NS);
    static final DeferredHolder<EntityType<?>, EntityType<CoralArrow>> TYPE = TYPES.register("coraliumarrow",
            () -> EntityType.Builder.<CoralArrow>of(CoralArrow::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).clientTrackingRange(4).updateInterval(10).build(Catalog.PREFIX + "coraliumarrow"));

    static void register(IEventBus bus) { TYPES.register(bus); }
    private CoralArrow(EntityType<? extends CoralArrow> type, Level level) { super(type, level); }
    private CoralArrow(Player player, Level level, ItemStack pickup, ItemStack weapon) {
        super(TYPE.get(), player, level, pickup, weapon);
    }

    @Override protected ItemStack getDefaultPickupItem() { return new ItemStack(Items.ARROW); }
    @Override protected float getWaterInertia() { return 0.6F; }

    @Override protected void doPostHurtEffects(LivingEntity victim) {
        super.doPostHurtEffects(victim);
        if (!level().isClientSide && !Afflictions.CORAL.get().immune(victim))
            victim.addEffect(new MobEffectInstance(Afflictions.CORAL, 100));
    }

    static final class Longbow extends BowItem {
        Longbow() { super(new Properties().durability(637)); }
        @Override public Component getName(ItemStack stack) { return super.getName(stack).copy().withStyle(ChatFormatting.AQUA); }
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.corbow.1"));
            lines.add(Component.translatable("tooltip.corbow.2"));
        }
        @Override public boolean isValidRepairItem(ItemStack stack, ItemStack material) {
            return material.is(Materials.items.get("cingot").get()) || super.isValidRepairItem(stack, material);
        }
        @Override public void releaseUsing(ItemStack bow, Level level, LivingEntity owner, int left) {
            if (!(owner instanceof Player player)) return;
            boolean infinite = player.getAbilities().instabuild || EnchantmentsAC.level(bow, Enchantments.INFINITY) > 0;
            var ammo = player.getProjectile(bow);
            boolean canShoot = !ammo.isEmpty() || infinite;
            int charge = EventHooks.onArrowLoose(bow, level, player, getUseDuration(bow, owner) - left, canShoot);
            if (charge < 0 || !canShoot) return;
            float force = getPowerForTime(charge);
            if (force < 0.1F) return;
            if (ammo.isEmpty()) ammo = new ItemStack(Items.ARROW);
            boolean free = infinite && ammo.getItem() instanceof ArrowItem;
            if (!level.isClientSide) {
                var arrow = new CoralArrow(player, level, ammo.copyWithCount(1), bow);
                arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 3 * force, 1);
                arrow.setCritArrow(force == 1);
                // 1.21.1 AbstractArrow 传入 weapon 后已由数据驱动附魔自动处理力量、冲击与火矢。
                if (EnchantmentsAC.level(bow, Enchantments.FLAME) > 0) arrow.igniteForSeconds(100);
                if (free) arrow.pickup = Pickup.CREATIVE_ONLY;
                bow.hurtAndBreak(1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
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
