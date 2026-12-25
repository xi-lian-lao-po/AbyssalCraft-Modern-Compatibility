package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.*;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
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
                    .sized(0.5F, 0.5F).clientTrackingRange(4).updateInterval(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Catalog.NS, "coraliumarrow"))));

    static void register(IEventBus bus) { TYPES.register(bus); }
    private CoralArrow(EntityType<? extends CoralArrow> type, Level level) { super(type, level); }
    private CoralArrow(Player player, Level level, ItemStack pickup, ItemStack weapon) {
        super(TYPE.get(), player, level, pickup, weapon);
    }

    @Override protected ItemStack getDefaultPickupItem() { return new ItemStack(Items.ARROW); }
    @Override protected float getWaterInertia() { return 0.6F; }

    @Override protected void doPostHurtEffects(LivingEntity victim) {
        super.doPostHurtEffects(victim);
        if (!level().isClientSide() && !Afflictions.CORAL.get().immune(victim))
            victim.addEffect(new MobEffectInstance(Afflictions.CORAL, 100));
    }

    static final class Longbow extends BowItem {
        Longbow() {
            super(Materials.itemProps("corbow").durability(637)
                    .repairable(TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Catalog.NS, "repair/cingot"))));
        }
        @Override public Component getName(ItemStack stack) { return super.getName(stack).copy().withStyle(ChatFormatting.AQUA); }
        @SuppressWarnings("deprecation")
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            lines.accept(Component.translatable("tooltip.corbow.1"));
            lines.accept(Component.translatable("tooltip.corbow.2"));
        }
        @Override public boolean releaseUsing(ItemStack bow, Level level, LivingEntity owner, int left) {
            if (!(owner instanceof Player player)) return false;
            boolean infinite = player.getAbilities().instabuild || EnchantmentsAC.level(bow, Enchantments.INFINITY) > 0;
            var ammo = player.getProjectile(bow);
            boolean canShoot = !ammo.isEmpty() || infinite;
            int charge = EventHooks.onArrowLoose(bow, level, player, getUseDuration(bow, owner) - left, canShoot);
            if (charge < 0 || !canShoot) return false;
            float force = getPowerForTime(charge);
            if (force < 0.1F) return false;
            if (ammo.isEmpty()) ammo = new ItemStack(Items.ARROW);
            boolean free = infinite && ammo.getItem() instanceof ArrowItem;
            if (!level.isClientSide()) {
                var arrow = new CoralArrow(player, level, ammo.copyWithCount(1), bow);
                arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 3 * force, 1);
                arrow.setCritArrow(force == 1);
                // 传入 weapon 后由数据驱动附魔自动处理力量、冲击与火矢。
                if (EnchantmentsAC.level(bow, Enchantments.FLAME) > 0) arrow.igniteForSeconds(100);
                if (free) arrow.pickup = Pickup.CREATIVE_ONLY;
                bow.hurtAndBreak(1, player, player.getUsedItemHand().asEquipmentSlot());
                level.addFreshEntity(arrow);
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.NEUTRAL,
                    1, 1F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + force * 0.5F);
            if (!free) {
                ammo.shrink(1);
                if (ammo.isEmpty()) player.getInventory().removeItem(ammo);
            }
            player.awardStat(Stats.ITEM_USED.get(this));
            return true;
        }
    }
}
