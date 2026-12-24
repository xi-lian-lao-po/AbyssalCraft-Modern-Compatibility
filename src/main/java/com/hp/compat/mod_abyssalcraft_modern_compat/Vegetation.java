package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.grower.AbstractTreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.*;

final class Vegetation {
    static Block block(String name) { return Materials.blocks.get(name).get(); }
    static Block create(String id) {
        return switch (id) {
            case "dltsapling", "dreadsapling" -> new SaplingBlock(new Grower(id.equals("dreadsapling")),
                    Properties.copy(Blocks.OAK_SAPLING));
            case "dltleaves", "dreadleaves" -> new LeavesBlock(Properties.copy(Blocks.OAK_LEAVES)
                    .mapColor(id.equals("dltleaves") ? MapColor.COLOR_BLUE : MapColor.COLOR_RED).strength(0.2F, 1)) {
                @Override public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) { return 60; }
                @Override public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) { return 30; }
            };
            case "wastelandsthorn" -> new Thorn();
            case "luminousthistle" -> new SandPlant(Properties.copy(Blocks.DANDELION).lightLevel(s -> 7));
            case "abyssalsand" -> new Sand();
            case "fusedabyssalsand" -> new Block(Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).strength(0.5F, 2.5F).sound(SoundType.SAND));
            case "dreadgrass" -> new DreadGrass();
            case "dreadlandsdirt" -> new Block(Properties.of().mapColor(MapColor.COLOR_RED).sound(SoundType.GRAVEL).strength(0.4F, 2)) {
                @Override public boolean canSustainPlant(BlockState state, BlockGetter level, BlockPos pos, Direction face, IPlantable plant) {
                    return fertile(level, pos, face, plant);
                }
            };
            default -> throw new IllegalArgumentException(id);
        };
    }

    private static final class Grower extends AbstractTreeGrower {
        private final ResourceKey<ConfiguredFeature<?, ?>> tree;
        Grower(boolean dread) {
            tree = ResourceKey.create(Registries.CONFIGURED_FEATURE,
                    ResourceLocation.fromNamespaceAndPath(Catalog.NS, dread ? "dreadlands_tree" : "darklands_oak"));
        }
        @Override protected ResourceKey<ConfiguredFeature<?, ?>> getConfiguredFeature(RandomSource random, boolean flowers) { return tree; }
    }

    private static class SandPlant extends BushBlock {
        SandPlant(Properties properties) { super(properties); }
        @Override protected boolean mayPlaceOn(BlockState soil, BlockGetter level, BlockPos pos) {
            return soil.is(block("abyssalsand")) || soil.is(block("fusedabyssalsand")) || super.mayPlaceOn(soil, level, pos);
        }
    }

    private static final class Thorn extends SandPlant {
        Thorn() { super(Properties.copy(Blocks.DEAD_BUSH).sound(SoundType.GRASS)); }
        @Override public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
            if (!level.isClientSide && entity instanceof Player player && player.getItemBySlot(EquipmentSlot.FEET).isEmpty()
                    && player.getItemBySlot(EquipmentSlot.LEGS).isEmpty()) player.hurt(level.damageSources().cactus(), 1);
        }
    }

    private static boolean exposed(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).getLightBlock(level, pos) <= 2;
    }

    private static final class Sand extends Block {
        private static final ResourceLocation WASTELAND = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "abyssal_wasteland");
        Sand() { super(Properties.of().mapColor(MapColor.SAND).strength(0.5F, 2.5F).sound(SoundType.SAND).randomTicks()); }
        @Override public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (!level.dimension().location().equals(WASTELAND) || !level.isAreaLoaded(pos, 3) || random.nextInt(10) != 0) return;
            BlockPos above = pos.above();
            if (level.getFluidState(above).isEmpty() && exposed(level, above))
                level.setBlockAndUpdate(pos, block("fusedabyssalsand").defaultBlockState());
        }
    }

    private static boolean fertile(BlockGetter level, BlockPos pos, Direction face, IPlantable plant) {
        PlantType type = plant.getPlantType(level, pos.relative(face));
        if (type == PlantType.PLAINS) return true;
        if (type == PlantType.BEACH) {
            for (Direction side : Direction.Plane.HORIZONTAL)
                if (level.getFluidState(pos.relative(side)).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    private static final class DreadGrass extends GrassBlock {
        DreadGrass() { super(Properties.copy(Blocks.GRASS_BLOCK).mapColor(MapColor.COLOR_RED).strength(0.4F).sound(SoundType.GRASS)); }
        @Override public boolean canSustainPlant(BlockState state, BlockGetter level, BlockPos pos, Direction face, IPlantable plant) {
            return fertile(level, pos, face, plant);
        }
        @Override public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (!level.isAreaLoaded(pos, 3)) return;
            Block dirt = block("dreadlandsdirt");
            if (level.getMaxLocalRawBrightness(pos.above()) < 4 && !exposed(level, pos.above())) {
                level.setBlockAndUpdate(pos, dirt.defaultBlockState());
                return;
            }
            boolean spread = SurfaceOres.SPREAD.get();
            for (int i = 0; i < 4; i++) {
                BlockPos target = pos.offset(random.nextInt(3) - 1, random.nextInt(5) - 3, random.nextInt(3) - 1);
                BlockState ground = level.getBlockState(target);
                if (!ground.is(dirt) && !(spread && (ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.DIRT)))) continue;
                if (exposed(level, target.above())) {
                    level.setBlockAndUpdate(target, defaultBlockState().setValue(SNOWY, level.getBlockState(target.above()).is(net.minecraft.tags.BlockTags.SNOW)));
                } else if (ground.is(Blocks.DIRT) && level.getFluidState(target.above()).isEmpty()) {
                    level.setBlockAndUpdate(target, dirt.defaultBlockState());
                }
            }
        }
    }
}
