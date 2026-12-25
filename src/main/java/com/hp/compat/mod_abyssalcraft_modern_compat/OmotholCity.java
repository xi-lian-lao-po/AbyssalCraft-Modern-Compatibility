package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.neoforged.neoforge.common.ModConfigSpec;
import static com.hp.compat.mod_abyssalcraft_modern_compat.CityPlan.Group.*;

final class OmotholCity extends Feature<NoneFeatureConfiguration> {
    private static ModConfigSpec.BooleanValue enabled;
    private final Map<ServerLevel, CityPlan> cities = new WeakHashMap<>();
    OmotholCity() { super(NoneFeatureConfiguration.CODEC); }

    static void configure(ModConfigSpec.Builder config) {
        enabled = config.define("generateOmotholStructures", true);
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        var level = ctx.level().getLevel();
        if (!enabled.get() || !level.dimension().location().toString().equals(GatewayRoute.WORLDS.get(3))) return false;
        int z = ctx.origin().getZ() >> 4;
        // 旧代码横向条件为恒真，实际保留的是神殿所在的整条区块带。
        if (z >= -1 && z <= 6) return false;
        CityPlan city;
        synchronized (cities) {
            city = cities.computeIfAbsent(level, k -> new CityPlan());
        }
        return new Attempt(ctx.level(), ctx.random(), ctx.origin(), city).generate();
    }

    private record Attempt(WorldGenLevel world, RandomSource rng, BlockPos chunk, CityPlan plan) {
        private BlockPos choose(int range) {
            return chunk.offset(range + rng.nextInt(range), 0, range + rng.nextInt(range));
        }

        boolean generate() {
            boolean any = false;
            var probe = choose(8);
            if (plan.available(CITY, probe.getX(), probe.getZ())) {
                var design = CityPlan.BUILDINGS.get(rng.nextInt(CityPlan.BUILDINGS.size()));
                any = building(CITY, probe, choose(design.range()), design);
            }
            probe = chunk.offset(rng.nextInt(2) + 1, 0, rng.nextInt(2) + 1);
            if (rng.nextBoolean() && plan.available(TEMPLE, probe.getX(), probe.getZ()))
                any |= building(TEMPLE, probe, probe, CityPlan.TEMPLE);
            probe = choose(8);
            if (rng.nextBoolean() && plan.available(TOWER, probe.getX(), probe.getZ()))
                any |= tower(probe);
            probe = choose(7);
            if (rng.nextBoolean() && plan.available(STORAGE, probe.getX(), probe.getZ()))
                any |= building(STORAGE, probe, probe, CityPlan.STORAGE);
            return any;
        }

        private BlockPos ground(BlockPos p) {
            var surface = world.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, p);
            while (world.isEmptyBlock(surface) && surface.getY() > 2) surface = surface.below();
            return surface;
        }

        private boolean stone(BlockPos at) {
            var state = world.getBlockState(at);
            for (int i = 0; i < 8; i++) {
                if (state.is(Vegetation.block(Catalog.LEGACY.get("stone/" + i)))) return true;
            }
            return false;
        }

        private boolean supported(BlockPos center, int dx, int dz) {
            return stone(center) && stone(center.north(dz)) && stone(center.south(dz))
                    && stone(center.west(dx)) && stone(center.east(dx));
        }

        private boolean tower(BlockPos probe) {
            var floor = ground(probe);
            if (floor.getY() <= 1 || !supported(floor, 6, 6)) return false;
            return place(TOWER, probe, floor.offset(-6, 1, -6), "tower_1", Rotation.NONE);
        }

        private boolean building(CityPlan.Group group, BlockPos probe, BlockPos start, CityPlan.Design design) {
            var floor = ground(start);
            if (floor.getY() <= 1) return false;
            int turn = rng.nextInt(4);
            var frame = design.frame(turn);
            var origin = floor.offset(frame.x(), 0, frame.z());
            var center = origin.offset(frame.centerX(), 0, frame.centerZ());
            if (!supported(center, Math.abs(frame.centerX()), Math.abs(frame.centerZ()))) return false;
            int top = world.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, center).getY();
            origin = origin.offset(0, Math.max(0, top-origin.getY()) - design.lower(), 0);
            return place(group, probe, origin, design.name(), Rotation.values()[turn]);
        }

        private StructureTemplate template(String name) {
            var id = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "omothol/" + name);
            return world.getLevel().getServer().getStructureManager().get(id).orElse(null);
        }

        private boolean fits(StructureTemplate part, BlockPos origin, StructurePlaceSettings settings) {
            if (part == null) return false;
            var box = part.getBoundingBox(settings, origin);
            return box.minY() >= world.getMinBuildHeight() && box.maxY() < world.getMaxBuildHeight()
                    && world.ensureCanWrite(new BlockPos(box.minX(), box.minY(), box.minZ()))
                    && world.ensureCanWrite(new BlockPos(box.maxX(), box.maxY(), box.maxZ()));
        }

        private boolean place(CityPlan.Group group, BlockPos probe, BlockPos pos, String name, Rotation turn) {
            var settings = new StructurePlaceSettings().setRotation(turn).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING).setIgnoreEntities(true)
                    .addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
            var main = template(name);
            if (!fits(main, pos, settings)) return false;
            var site = new CityPlan.Site(group, pos.getX(), pos.getZ());
            if (!plan.reserve(site, probe.getX(), probe.getZ())) return false;
            boolean done = false;
            try {
                StructureTemplate extra = null;
                BlockPos anchor = pos;
                if (group == TOWER) {
                    extra = template("tower_2");
                    anchor = pos.above(32);
                } else if (group == STORAGE) {
                    extra = template("crates_" + (1 + rng.nextInt(4)));
                    anchor = pos.offset(new BlockPos(4, 0, 4).rotate(turn));
                }
                if ((group == TOWER || group == STORAGE) && !fits(extra, anchor, settings)) return false;
                if (!main.placeInWorld(world, pos, pos, settings, world.getRandom(), 2)) return false;
                if (extra != null && !extra.placeInWorld(world, anchor, anchor, settings, world.getRandom(), 2)) return false;
                var markers = new HashMap<BlockPos, String>();
                var marked = extra == null ? main : extra;
                for (var info : marked.filterBlocks(anchor, settings, Blocks.STRUCTURE_BLOCK)) {
                    if (info.nbt() != null) markers.put(info.pos(), info.nbt().getString("metadata"));
                }
                CityMarkers.apply(world, rng, name, turn, markers);
                done = true;
                return true;
            } finally {
                if (!done) plan.cancel(site);
            }
        }
    }
}
