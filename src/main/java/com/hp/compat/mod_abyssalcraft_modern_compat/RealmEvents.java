package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

final class RealmEvents {
    private static final ResourceKey<Level> OMOTHOL = ResourceKey.create(Registries.DIMENSION, Identifier.parse(GatewayRoute.WORLDS.get(3)));
    private static final ResourceKey<Level> DARK = ResourceKey.create(Registries.DIMENSION, Identifier.parse(GatewayRoute.WORLDS.get(4)));

    static void register(IEventBus bus) {
        bus.addListener((PlayerTickEvent.Post event) -> {
            if (!(event.getEntity() instanceof ServerPlayer player)
                    || !(player.level() instanceof ServerLevel server)
                    || server.dimension() != OMOTHOL || player.getY() > 0 || !player.isAlive()) return;
            var target = server.getServer().getLevel(DARK);
            if (target == null || !player.canTeleport(server, target)) return;
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20));
            GatekeeperForce.transfer(player, server, false);
        });
        bus.addListener((EntityTickEvent.Post event) -> {
            if (!(event.getEntity() instanceof LivingEntity entity)) return;
            if (entity.level().isClientSide() && entity.level().dimension() == DARK && !(entity instanceof Player)
                    && SurfaceOres.ENTITY_PARTICLES.get() && !Afflictions.listed(entity, "shadow_entities"))
                entity.level().addParticle(ParticleTypes.LARGE_SMOKE, entity.getRandomX(.5), entity.getRandomY(),
                        entity.getRandomZ(.5), 0, 0, 0);
        });
        bus.addListener((EntityTeleportEvent event) -> {
            if (!(event instanceof EntityTeleportEvent.EnderEntity || event instanceof EntityTeleportEvent.EnderPearl
                    || event instanceof EntityTeleportEvent.ItemConsumption)) return;
            if (!(event.getEntity() instanceof LivingEntity entity) || entity instanceof Jzahar
                    || entity.level().dimension() != OMOTHOL) return;
            event.setCanceled(true);
            if (!(entity.level() instanceof ServerLevel server)) return;
            if (event instanceof EntityTeleportEvent.EnderPearl pearl)
                entity.hurtServer(server, server.damageSources().fall(), pearl.getAttackDamage());
            entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 200, 1));
            entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 1));
        });
        bus.addListener((LivingDropsEvent event) -> {
            var mob = event.getEntity();
            if (mob instanceof AbyssDragon.Asorah || mob instanceof Chagaroth || mob instanceof Jzahar || mob instanceof Sacthoth)
                event.getDrops().add(new ItemEntity(mob.level(), mob.getX(), mob.getY(), mob.getZ(),
                        new ItemStack(Materials.items.get("scroll_greater").get())));
        });
    }

    static void shadowDeath(ServerLevel world, LivingDeathEvent event) {
        var victim = event.getEntity();
        var damage = event.getSource();
        if (world.dimension() != DARK && !damage.is(Afflictions.SHADOW)
                && !(damage.getEntity() instanceof Mob mob && Afflictions.listed(mob, "shadow_entities"))) return;
        boolean player = victim instanceof Player;
        if (!player && (Afflictions.listed(victim, "shadow_entities") || !world.getRandom().nextBoolean())) return;
        var form = player ? ShadowMob.Form.MONSTER : victim.getBbHeight() >= 2.2F ? ShadowMob.Form.BEAST
                : victim.getBbHeight() >= 1.2F ? ShadowMob.Form.MONSTER : ShadowMob.Form.CREATURE;
        var shadow = AbyssalMobs.SHADOWS.get(form).get().create(world, null, victim.blockPosition(),
                EntitySpawnReason.CONVERSION, false, false);
        if (shadow == null) return;
        shadow.copyPosition(victim);
        if (player || victim.hasCustomName()) shadow.setCustomName(victim.getName());
        if (player) shadow.setPersistenceRequired();
        if (world.addFreshEntity(shadow) && player) world.levelEvent(1016, victim.blockPosition(), 0);
    }
}
