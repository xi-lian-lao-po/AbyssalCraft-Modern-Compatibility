package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;

final class Disruptions {
    private static final List<String> COMMON = List.of("lightning", "fire", "spawnShoggoth", "poisonPotion", "slownessPotion",
            "weaknessPotion", "witherPotion", "coraliumPotion", "potentialEnergy", "freeze", "swarmShadow", "fireRain",
            "displace", "randomTeleport", "potentialEnergyDrain", "ooze", "randomSwarm", "randomSpawn");
    private static final List<String> SHUB = List.of("swarmSheep", "animalCorruption", "spawnShubOffspring");

    static void trigger(ServerLevel world, BlockPos pos, boolean shub) {
        if (SurfaceOres.NO_DISRUPTIONS.get()) return;
        var flash = EntityType.LIGHTNING_BOLT.create(world);
        if (flash != null) {
            flash.moveTo(Vec3.atBottomCenterOf(pos.above()));
            flash.setVisualOnly(true);
            world.addFreshEntity(flash);
        }
        var rng = world.random;
        int index = rng.nextInt(COMMON.size() + (shub ? SHUB.size() : 0));
        String name = index < COMMON.size() ? COMMON.get(index) : SHUB.get(index - COMMON.size());
        var area = new AABB(pos).inflate(16);
        List<Player> players = world.getEntitiesOfClass(Player.class, area);
        switch (name) {
            case "lightning" -> {
                for (Player player : players) if (rng.nextInt(10) == 0) {
                    var bolt = EntityType.LIGHTNING_BOLT.create(world);
                    if (bolt != null) {
                        bolt.moveTo(player.position());
                        world.addFreshEntity(bolt);
                    }
                }
            }
            case "fire" -> players.forEach(player -> player.setSecondsOnFire(20));
            case "freeze" -> players.forEach(player -> player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 14)));
            case "fireRain" -> {
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                    if (x == 0 && z == 0 || !rng.nextBoolean()) continue;
                    var fireball = EntityType.FIREBALL.create(world);
                    if (fireball == null) continue;
                    fireball.moveTo(pos.getX() + 2.5 * x, pos.getY() + 10, pos.getZ() + 2.5 * z);
                    fireball.yPower = -0.1;
                    world.addFreshEntity(fireball);
                }
            }
            case "poisonPotion", "slownessPotion", "weaknessPotion", "witherPotion", "coraliumPotion" -> {
                MobEffect effect = switch (name) {
                    case "poisonPotion" -> MobEffects.POISON;
                    case "slownessPotion" -> MobEffects.MOVEMENT_SLOWDOWN;
                    case "weaknessPotion" -> MobEffects.WEAKNESS;
                    case "witherPotion" -> MobEffects.WITHER;
                    default -> Afflictions.CORAL.get();
                };
                for (LivingEntity entity : world.getEntitiesOfClass(LivingEntity.class, area)) {
                    if (effect instanceof Afflictions plague && plague.immune(entity)) continue;
                    entity.addEffect(new MobEffectInstance(effect, 600));
                }
            }
            case "potentialEnergy" -> drainPlayers(world, players, true);
            case "potentialEnergyDrain" -> {
                if (!(world.getBlockEntity(pos) instanceof Charm.Target source)
                        || !PotentialNetwork.drainCollectors(world, pos, source.rangeBonus()))
                    drainPlayers(world, players, false);
            }
            case "randomTeleport" -> {
                for (Player player : players)
                    player.randomTeleport(player.getX() + rng.nextDouble() * 64 - 32, player.getY() + rng.nextInt(64) - 32,
                            player.getZ() + rng.nextDouble() * 64 - 32, true);
            }
            case "displace" -> {
                var entities = world.getEntitiesOfClass(LivingEntity.class, area);
                for (var entity : entities) {
                    var other = entities.get(rng.nextInt(entities.size()));
                    Vec3 old = entity.position();
                    entity.teleportTo(other.getX(), other.getY(), other.getZ());
                    other.teleportTo(old.x, old.y, old.z);
                }
            }
            case "ooze" -> ooze(world, pos);
            case "animalCorruption" -> corrupt(world, pos, players);
            case "randomSwarm", "randomSpawn" -> {
                var options = world.getBiome(pos).value().getMobSettings().getMobs(MobCategory.MONSTER);
                int count = name.equals("randomSwarm") ? 4 : 1;
                for (int i = 0; i < count; i++) for (int attempt = 0; attempt < 10; attempt++) {
                    var entry = options.getRandom(rng);
                    if (entry.isEmpty()) return;
                    var type = entry.get().type;
                    if (EntityType.getKey(type).toString().equals(Catalog.PREFIX + "lesserdreadbeast")) continue;
                    spawn(world, pos, type);
                    break;
                }
            }
            case "spawnShoggoth" -> spawnGroup(world, pos, 1, "lessershoggoth");
            case "spawnShubOffspring" -> spawnGroup(world, pos, 1, "shuboffspring");
            case "swarmShadow" -> spawnGroup(world, pos, 4, "shadowcreature", "shadowmonster", "shadowbeast");
            case "swarmSheep" -> spawnGroup(world, pos, 4, "evilsheep", "minecraft:sheep");
            default -> throw new IllegalStateException(name);
        }
    }

    private static void drainPlayers(ServerLevel world, List<Player> players, boolean firstOnly) {
        for (Player player : players) for (var stack : player.getInventory().items) {
            if (!(stack.getItem() instanceof PotentialItem item) || item.energy(stack) <= 0) continue;
            float amount = item.energy(stack);
            item.store(stack, amount - amount / (firstOnly || world.random.nextInt(4) != 0 ? 10 : 2));
            if (firstOnly || stack.getDescriptionId().contains("nomicon")) player.hurt(world.damageSources().magic(), 2);
            if (firstOnly) break;
            world.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY(), player.getZ(), 3, 0.3, 0.8, 0.3, 0);
        }
    }

    private static void ooze(ServerLevel world, BlockPos pos) {
        int radius = 2 + world.random.nextInt(4);
        var ooze = Vegetation.block("shoggothblock");
        for (int x = -radius; x <= radius; x++) for (int y = -radius; y <= radius; y++) for (int z = -radius; z <= radius; z++) {
            if (!(Math.abs(x) < 2 && Math.abs(y) < 2 && Math.abs(z) < 2 && world.random.nextBoolean())
                    && world.random.nextInt(3) != 0) continue;
            BlockPos at = pos.offset(x, y, z);
            if (!world.hasChunkAt(at)) continue;
            var old = world.getBlockState(at);
            if ((!old.is(ooze) && !old.canBeReplaced()) || !old.getFluidState().isEmpty() || !ooze.defaultBlockState().canSurvive(world, at)) continue;
            int layers = old.is(ooze) ? Math.min(8, old.getValue(SnowLayerBlock.LAYERS) + 1) : world.random.nextInt(5) + 1;
            world.setBlockAndUpdate(at, ooze.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers));
        }
    }

    private static void spawnGroup(ServerLevel world, BlockPos pos, int count, String... ids) {
        for (String name : ids) {
            var type = EntityType.byString(name.contains(":") ? name : Catalog.PREFIX + name);
            if (type.isPresent()) for (int i = 0; i < count; i++) spawn(world, pos, type.get());
        }
    }

    private static void spawn(ServerLevel world, BlockPos pos, EntityType<?> type) {
        var rng = world.random;
        for (int i = 0; i < 10; i++) {
            BlockPos test = pos.offset(rng.nextInt(32) - 16, rng.nextInt(32) - 16, rng.nextInt(32) - 16);
            if (!world.hasChunkAt(test)) continue;
            if (world.canSeeSky(test)) test = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, test);
            if (NaturalSpawner.isSpawnPositionOk(SpawnPlacements.Type.ON_GROUND, world, test, type)
                    && type.spawn(world, test, MobSpawnType.EVENT) != null) return;
        }
        BlockPos fallback = pos.offset(rng.nextInt(5) - rng.nextInt(5), rng.nextInt(3) - 1, rng.nextInt(5) - rng.nextInt(5));
        if (world.hasChunkAt(fallback)) type.spawn(world, fallback, MobSpawnType.EVENT);
    }

    private static void corrupt(ServerLevel world, BlockPos pos, List<Player> players) {
        for (Animal animal : world.getEntitiesOfClass(Animal.class, new AABB(pos).inflate(64))) {
            if (animal instanceof AbstractHorse && animal.getMobType() != MobType.UNDEAD) {
                if (world.random.nextBoolean()) animal.convertTo(EntityType.ZOMBIE_HORSE, false);
                else animal.convertTo(EntityType.SKELETON_HORSE, false);
            } else if (animal instanceof Wolf wolf && wolf.isTame() && !players.isEmpty()) {
                wolf.setTame(false);
                wolf.setOwnerUUID(null);
                wolf.setOrderedToSit(false);
                wolf.startPersistentAngerTimer();
                wolf.setTarget(players.get(world.random.nextInt(players.size())));
            } else if (animal instanceof Cat cat && cat.isTame()) {
                cat.setTame(false);
                cat.setOwnerUUID(null);
                cat.setOrderedToSit(false);
            } else if (animal instanceof Rabbit rabbit && rabbit.getVariant() != Rabbit.Variant.EVIL) {
                rabbit.setVariant(Rabbit.Variant.EVIL);
            } else {
                String name = animal instanceof Cow ? "evilcow" : animal instanceof Sheep ? "evilsheep" :
                        animal instanceof Pig ? "evilpig" : animal instanceof Chicken ? "evilchicken" : null;
                if (name == null) continue;
                EntityType.byString(Catalog.PREFIX + name).ifPresent(type -> {
                    if (type.spawn(world, animal.blockPosition(), MobSpawnType.EVENT) != null) animal.discard();
                });
            }
        }
    }
}
