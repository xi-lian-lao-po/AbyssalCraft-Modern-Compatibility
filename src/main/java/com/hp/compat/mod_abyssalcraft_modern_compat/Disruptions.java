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
    private static final List<String> SHUB = new ArrayList<>(COMMON);
    private static final int[] RAIN_X = {1, -1, 1, -1, 1, -1, 0, 0};
    private static final int[] RAIN_Z = {1, 1, -1, -1, 0, 0, 1, -1};
    static {
        SHUB.addAll(COMMON.indexOf("ooze"), List.of("swarmSheep", "animalCorruption"));
        SHUB.add("spawnShubOffspring");
    }

    static void trigger(ServerLevel world, BlockPos pos, boolean shub) {
        if (SurfaceOres.NO_DISRUPTIONS.get()) return;
        var flash = EntityType.LIGHTNING_BOLT.create(world);
        if (flash != null) {
            flash.moveTo(Vec3.atBottomCenterOf(pos.above()));
            flash.setVisualOnly(true);
            world.addFreshEntity(flash);
        }
        var rng = world.random;
        var pool = shub ? SHUB : COMMON;
        String name = pool.get(rng.nextInt(pool.size()));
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
            case "fire" -> players.forEach(player -> player.igniteForSeconds(20));
            case "freeze" -> players.forEach(player -> player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 14)));
            case "fireRain" -> {
                for (int i = 0; i < RAIN_X.length; i++) {
                    if (!rng.nextBoolean()) continue;
                    int x = RAIN_X[i], z = RAIN_Z[i];
                    var fireball = EntityType.FIREBALL.create(world);
                    if (fireball == null) continue;
                    fireball.moveTo(pos.getX() + 2.5 * x, pos.getY() + 10, pos.getZ() + 2.5 * z);
                    fireball.setDeltaMovement(0, -0.1, 0);
                    fireball.accelerationPower = 0.1;
                    world.addFreshEntity(fireball);
                }
            }
            case "poisonPotion", "slownessPotion", "weaknessPotion", "witherPotion", "coraliumPotion" -> {
                Holder<MobEffect> effect = switch (name) {
                    case "poisonPotion" -> MobEffects.POISON;
                    case "slownessPotion" -> MobEffects.MOVEMENT_SLOWDOWN;
                    case "weaknessPotion" -> MobEffects.WEAKNESS;
                    case "witherPotion" -> MobEffects.WITHER;
                    default -> Afflictions.CORAL;
                };
                for (LivingEntity entity : world.getEntitiesOfClass(LivingEntity.class, area)) {
                    if (effect.value() instanceof Afflictions plague && plague.immune(entity)) continue;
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
                    SpellEffects.teleport(world, player, player.getX() + rng.nextDouble() * 64 - 32, player.getY() + rng.nextInt(64) - 32,
                            player.getZ() + rng.nextDouble() * 64 - 32);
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
                for (int i = 0; i < count; i++) for (int attempt = 0; attempt <= 10; attempt++) {
                    var entry = options.getRandom(rng);
                    if (entry.isEmpty()) return;
                    var type = entry.get().type;
                    if (type == AbyssalMobs.BEAST.get()) continue;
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
        if (!(type.create(world) instanceof Mob mob)) return;
        var rng = world.random;
        int ox = pos.getX() + rng.nextInt(16), oy = pos.getY() + rng.nextInt(16), oz = pos.getZ() + rng.nextInt(16);
        int x = ox, y = oy, z = oz;
        boolean spawned = false;
        for (int i = 0; !spawned && i < 10; i++) {
            BlockPos probe = new BlockPos(x, y, z);
            if (world.hasChunkAt(probe)) {
                // 旧逻辑在地表检测落脚条件，但实际生成坐标取本轮的随机高度。
                if (world.canSeeSkyFromBelowWater(probe))
                    probe = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, probe);
                if (SpawnPlacementTypes.ON_GROUND.isSpawnPositionOk(world, probe, type))
                    spawned = place(world, mob, x + .5, y + .5, z + .5);
            }
            x += rng.nextInt(5) - rng.nextInt(5);
            z += rng.nextInt(5) - rng.nextInt(5);
            while (x < pos.getX() - 16 || x >= pos.getX() + 16 || z < pos.getZ() - 16 || z >= pos.getZ() + 16
                    || y < pos.getY() - 16 || y >= pos.getY() + 16) {
                x = ox + rng.nextInt(5) - rng.nextInt(16);
                y = oy + rng.nextInt(5) - rng.nextInt(16);
                z = oz + rng.nextInt(5) - rng.nextInt(16);
            }
        }
        if (!spawned) place(world, mob, pos.getX() + (rng.nextDouble() - rng.nextDouble()) * 4 + .5,
                pos.getY() + rng.nextInt(3) - 1, pos.getZ() + (rng.nextDouble() - rng.nextDouble()) * 4 + .5);
    }
    private static boolean place(ServerLevel world, Mob mob, double x, double y, double z) {
        var pos = BlockPos.containing(x, y, z);
        if (!world.hasChunkAt(pos)) return false;
        mob.moveTo(x, y, z, world.random.nextFloat() * 360, 0);
        mob.finalizeSpawn(world, world.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        world.addFreshEntityWithPassengers(mob);
        return true;
    }

    private static void corrupt(ServerLevel world, BlockPos pos, List<Player> players) {
        for (Animal animal : world.getEntitiesOfClass(Animal.class, new AABB(pos).inflate(64))) {
            if (animal instanceof AbstractHorse && !EnchantmentsAC.isUndead(animal)) {
                if (world.random.nextBoolean()) animal.convertTo(EntityType.ZOMBIE_HORSE, false);
                else animal.convertTo(EntityType.SKELETON_HORSE, false);
            } else if (animal instanceof Wolf wolf && wolf.isTame() && !players.isEmpty()) {
                wolf.setTame(false, false);
                wolf.setOwnerUUID(null);
                wolf.setOrderedToSit(false);
                wolf.startPersistentAngerTimer();
                wolf.setTarget(players.get(world.random.nextInt(players.size())));
            } else if (animal instanceof Cat cat && cat.isTame()) {
                cat.setTame(false, false);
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
