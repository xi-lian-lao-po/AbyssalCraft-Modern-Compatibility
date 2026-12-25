package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.common.ModConfigSpec;

final class EncounterBlock extends Block implements EntityBlock {
    private static ModConfigSpec.IntValue playerRange, limit, interval, searchRange;
    private static final VoxelShape SOFT = box(0, 0, 0, 16, 13.6, 16);
    private final String target;
    private final int radius;
    private final boolean biomass;

    static void configure(ModConfigSpec.Builder cfg) {
        playerRange = cfg.defineInRange("biomassPlayerDistance", 16, 5, 48);
        limit = cfg.defineInRange("biomassMaxSpawn", 6, 1, 10);
        interval = cfg.defineInRange("biomassCooldown", 400, 40, 1200);
        searchRange = cfg.defineInRange("biomassShoggothDistance", 32, 5, 48);
    }

    EncounterBlock(String id) {
        super(id.equals("shoggothbiomass") ? Materials.blockProps().mapColor(MapColor.COLOR_GREEN).strength(1, 18)
                .sound(SoundType.SAND).lightLevel(s -> 7).noOcclusion() : Materials.blockProps().noCollision().noOcclusion());
        biomass = id.equals("shoggothbiomass");
        target = switch (id) {
            case "chagarothspawner" -> "chagaroth";
            case "dreadguardspawner" -> "dreadguard";
            case "gatekeeperminionspawner" -> "jzaharminion";
            case "jzaharspawner" -> "jzahar";
            case "shoggothbiomass" -> "lessershoggoth";
            default -> throw new IllegalArgumentException(id);
        };
        radius = target.equals("chagaroth") ? 32 : target.equals("jzahar") ? 12 : 16;
    }

    @Override public RenderShape getRenderShape(BlockState state) { return biomass ? RenderShape.MODEL : RenderShape.INVISIBLE; }
    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return biomass ? SOFT : Shapes.empty();
    }
    @Override protected ItemStack getCloneItemStack(LevelReader world, BlockPos pos, BlockState state, boolean includeData) {
        return biomass ? new ItemStack(this) : ItemStack.EMPTY;
    }
    @Override protected void entityInside(BlockState state, Level world, BlockPos pos, Entity entity,
                                          InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        if (biomass && !EntityType.getKey(entity.getType()).toString().equals(Catalog.PREFIX + "lessershoggoth"))
            entity.setDeltaMovement(entity.getDeltaMovement().multiply(0.4, 1, 0.4));
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Trigger(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level world, BlockState state, BlockEntityType<T> type) {
        if (world.isClientSide() || type != Storage.ENCOUNTER.get()) return null;
        return (level, pos, current, tile) -> {
            if (tile instanceof Trigger t && level instanceof ServerLevel server) t.tick(server, this);
        };
    }

    static final class Trigger extends BlockEntity {
        private int cooldown, spawned;

        void setCooldown(int value) {
            cooldown = value;
            setChanged();
        }
        private boolean resolved;
        private EntityType<?> type;

        Trigger(BlockPos pos, BlockState state) { super(Storage.ENCOUNTER.get(), pos, state); }

        @Override protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            output.putInt("Cooldown", cooldown);
            output.putInt("SpawnedShoggoths", spawned);
        }

        @Override protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            cooldown = Math.max(0, input.getIntOr("Cooldown", 0));
            spawned = Math.max(0, input.getIntOr("SpawnedShoggoths", 0));
        }

        private void tick(ServerLevel world, EncounterBlock block) {
            if (!resolved) {
                type = EntityType.byString(Catalog.PREFIX + block.target).orElse(null);
                resolved = true;
            }
            // 目标实体未注册时不消耗触发器，保留进度供下次载入。
            if (type == null || world.getDifficulty() == Difficulty.PEACEFUL) return;
            BlockPos pos = worldPosition;
            if (!block.biomass) {
                var player = world.getNearestPlayer(pos.getX()+0.5, pos.getY()+0.5, pos.getZ()+0.5, block.radius, true);
                if (player == null || player.isCreative() || block.radius == 12 && player.getY() < pos.getY()-1) return;
                if (summon(world, pos, false)) world.removeBlock(pos, false);
                return;
            }
            if (!world.getGameRules().get(GameRules.SPAWN_MOBS)) return;
            if (++cooldown < interval.get()) {
                if ((cooldown & 31) == 0) setChanged();
                return;
            }
            cooldown = world.getRandom().nextInt(10);
            setChanged();
            reset(world, true);
            if (world.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), playerRange.get(), false) == null) return;
            if (world.getEntities((Entity)null, new AABB(pos).inflate(searchRange.get()), e -> e.getType() == type).size() >= limit.get()) return;
            var at = spawnPoint(world, pos);
            if (at == null || !summon(world, at, true)) return;
            if (++spawned >= 5) world.setBlock(pos, Vegetation.block("monolithstone").defaultBlockState(), UPDATE_CLIENTS);
            else setChanged();
        }

        private boolean summon(ServerLevel world, BlockPos at, boolean soft) {
            if (!(type.create(world, EntitySpawnReason.SPAWNER) instanceof Mob mob)) return false;
            mob.snapTo(at.getX(), at.getY(), at.getZ(), soft ? mob.getYRot() : Mth.wrapDegrees(world.getRandom().nextFloat()*360F),
                    soft ? mob.getXRot() : 10F);
            if (soft && at.getY() >= worldPosition.getY()+15)
                mob.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 10, 100));
            mob.finalizeSpawn(world, world.getCurrentDifficultyAt(worldPosition), EntitySpawnReason.SPAWNER, null);
            return world.addFreshEntity(mob);
        }

        @SuppressWarnings("deprecation")
        private static BlockPos spawnPoint(ServerLevel world, BlockPos pos) {
            if (world.isEmptyBlock(pos.above()) && world.isEmptyBlock(pos.above(2))) return pos.above();
            for (int step = 1; step <= 4; step *= 4) {
                for (int x = -step; x <= step; x += step) for (int z = -step; z <= step; z += step) {
                    BlockPos p = pos.offset(x, 1, z);
                    if (world.hasChunkAt(p) && !world.getBlockState(p).isSolid()) return p;
                }
            }
            if (!world.getBlockState(pos.above(2)).isSolid()) return pos.above(2);
            BlockPos p = pos.above(world.getBlockState(pos.above(15)).isSolid() ? 20 : 15);
            return world.isOutsideBuildHeight(p) ? null : p;
        }

        private static final int[][] ADJACENT = {{-1,0},{0,-1},{-1,-1},{1,0},{0,1},{1,1},{-1,1},{1,-1}};
        private void reset(ServerLevel world, boolean again) {
            BlockPos pos = worldPosition;
            world.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX(), pos.getY(), pos.getZ(), 1, 0, 0, 0, 0);
            for (var offset : ADJACENT) {
                BlockPos p = pos.offset(offset[0], 0, offset[1]);
                if (world.hasChunkAt(p) && world.getBlockEntity(p) instanceof Trigger t &&
                        t.getBlockState().getBlock() instanceof EncounterBlock block && block.biomass) {
                    t.cooldown = world.getRandom().nextInt(30);
                    t.setChanged();
                    if (again) t.reset(world, false);
                }
            }
        }
    }
}
