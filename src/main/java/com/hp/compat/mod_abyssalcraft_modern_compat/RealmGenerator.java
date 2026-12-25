package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import static com.hp.compat.mod_abyssalcraft_modern_compat.TerrainNoise.*;

final class RealmGenerator extends ChunkGenerator {
    private static final MapCodec<RealmGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Regions.CODEC.codec().fieldOf("biome_source").forGetter(g -> g.regions),
            NoiseGeneratorSettings.CODEC.fieldOf("carving_settings").forGetter(g -> g.settings)
    ).apply(i, RealmGenerator::new));

    static void register(IEventBus bus) {
        var types = DeferredRegister.create(Registries.CHUNK_GENERATOR, Catalog.NS);
        types.register("realm", () -> CODEC);
        types.register(bus);
        var sources = DeferredRegister.create(Registries.BIOME_SOURCE, Catalog.NS);
        sources.register("realm", () -> Regions.CODEC);
        sources.register(bus);
        NeoForge.EVENT_BUS.addListener((LevelEvent.Load event) -> {
            if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel world
                    && world.getChunkSource().getGenerator() instanceof RealmGenerator generator && generator.realm != OMOTHOL) {
                var surface = world.getServer().overworld().getChunkSource().getGenerator();
                generator.regions.noise.amplified = SurfaceOres.AMPLIFIED.get() && surface instanceof NoiseBasedChunkGenerator noise
                        && noise.stable(NoiseGeneratorSettings.AMPLIFIED);
            }
        });
    }

    private static final class Regions extends BiomeSource {
        static final MapCodec<Regions> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(1, 4).fieldOf("realm").forGetter(b -> b.realm),
                Biome.CODEC.listOf().fieldOf("biomes").forGetter(b -> b.values)
        ).apply(i, Regions::new));
        final int realm;
        final List<Holder<Biome>> values;
        volatile TerrainNoise noise;
        Regions(int realm, List<Holder<Biome>> entries) {
            if (entries.size() != (realm == DREAD ? 4 : 1))
                throw new IllegalArgumentException("Invalid biome count in realm " + realm);
            this.realm = realm;
            values = List.copyOf(entries);
        }
        @Override protected MapCodec<Regions> codec() { return CODEC; }
        @Override protected Stream<Holder<Biome>> collectPossibleBiomes() { return values.stream(); }
        @Override public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
            return values.get(realm == DREAD && noise != null ? noise.layers.biome(x, z) : 0);
        }
    }

    private final Regions regions;
    private final int realm;
    private final Holder<NoiseGeneratorSettings> settings;
    private final NoiseBasedChunkGenerator carvers;
    private final BlockState rock, basin;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private static BlockState state(String id) { return Vegetation.block(id).defaultBlockState(); }

    RealmGenerator(Regions regions, Holder<NoiseGeneratorSettings> settings) {
        super(regions);
        this.regions = regions;
        realm = regions.realm;
        this.settings = settings;
        carvers = new NoiseBasedChunkGenerator(regions, settings);
        rock = state(switch (realm) {
            case WASTE -> "abystone";
            case DREAD -> "dreadstone";
            case OMOTHOL -> "omotholstone";
            default -> "darkstone";
        });
        basin = switch (realm) {
            case WASTE -> state("cwater");
            case DREAD -> state("abydreadstone");
            default -> AIR;
        };
    }

    @Override public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> sets, RandomState state, long seed) {
        regions.noise = new TerrainNoise(seed, realm);
        return super.createState(sets, state, seed);
    }

    @Override protected MapCodec<RealmGenerator> codec() { return CODEC; }
    @Override public int getMinY() { return 0; }
    @Override public int getGenDepth() { return 256; }
    @Override public net.minecraft.util.random.WeightedRandomList<MobSpawnSettings.SpawnerData> getMobsAt(
            Holder<Biome> biome, StructureManager structures, net.minecraft.world.entity.MobCategory category, BlockPos pos) {
        if ((realm == WASTE || realm == DREAD) && pos.getY() <= 5) {
            var registry = structures.registryAccess().registryOrThrow(Registries.BIOME);
            biome = registry.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(Registries.BIOME,
                    net.minecraft.resources.ResourceLocation.parse("abyssalcraft:dark_realm")));
        }
        if (SurfaceOres.PURGE_SPAWNS.get() && category == net.minecraft.world.entity.MobCategory.MONSTER
                && biome.unwrapKey().map(key -> key.location().getNamespace().equals(Catalog.NS)).orElse(false))
            return biome.value().modifiableBiomeInfo().getOriginalBiomeInfo().mobSpawnSettings().getMobs(category);
        return super.getMobsAt(biome, structures, category, pos);
    }

    @Override public int getSeaLevel() { return 63; }

    private BlockState raw(Grid grid, int x, int y, int z) {
        return grid.solid(x, y, z) ? rock : y < 63 ? basin : AIR;
    }

    @Override public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState state,
            StructureManager structures, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(() -> {
            var pos = chunk.getPos();
            Grid grid = regions.noise.grid(pos.x, pos.z);
            var floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
            var surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
            var cursor = new BlockPos.MutableBlockPos();
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                for (int y = (realm == OMOTHOL ? 127 : 255); y >= 0; y--) {
                    BlockState block = raw(grid, x, y, z);
                    if (block.isAir()) continue;
                    chunk.setBlockState(cursor.set(pos.getMinBlockX()+x, y, pos.getMinBlockZ()+z), block, false);
                    floor.update(x, y, z, block);
                    surface.update(x, y, z, block);
                }
            }
            return chunk;
        }, net.minecraft.Util.backgroundExecutor());
    }

    @Override public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk) {
        if (realm >= OMOTHOL) return;
        var cp = chunk.getPos();
        var grid = regions.noise.grid(cp.x, cp.z);
        var cursor = new BlockPos.MutableBlockPos();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int bx = cp.getMinBlockX() + x, bz = cp.getMinBlockZ() + z;
            var biome = region.getBiome(cursor.set(bx, 63, bz));
            BlockState top = rock, filler = rock;
            if (realm == WASTE) {
                top = state("fusedabyssalsand");
                filler = state("abyssalsand");
            } else if (biome.equals(regions.values.get(1))) {
                top = filler = basin;
            } else if (biome.equals(regions.values.get(2))) {
                top = state("dreadgrass");
                filler = state("dreadlandsdirt");
            }
            int depth = grid.soil[x + z*16], left = -1;
            for (int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z); y >= 6; y--) {
                var current = chunk.getBlockState(cursor.set(bx, y, bz));
                if (current.isAir()) left = -1;
                if (current != rock) continue;
                if (left == -1) {
                    left = depth;
                    if (depth <= 0 || y < 56 - depth) {
                        filler = rock;
                        top = AIR;
                    }
                    chunk.setBlockState(cursor, y >= 62 ? top : filler, false);
                } else if (left > 0) {
                    left--;
                    chunk.setBlockState(cursor, filler, false);
                }
            }
            chunk.setBlockState(cursor.set(bx, 0, bz), Blocks.BEDROCK.defaultBlockState(), false);
            for (int y = 1; y <= 4; y++) {
                BlockState post = (x & 3) == 2 && (z & 3) == 2
                        ? state(y == 3 ? "chiseled_darkstone_brick" : "darkstone_brick") : AIR;
                chunk.setBlockState(cursor.set(bx, y, bz), post, false);
            }
            chunk.setBlockState(cursor.set(bx, 5, bz), state("darkstone_cobble"), false);
        }
    }

    @Override public void applyCarvers(WorldGenRegion world, long seed, RandomState random, BiomeManager biomes,
            StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {
        if (realm == OMOTHOL || step != GenerationStep.Carving.AIR) return;
        carvers.applyCarvers(world, seed, random, biomes, structures, chunk, step);
        if (realm != DREAD) return;
        var pos = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 6; y < 32; y++) {
            pos.set(chunk.getPos().getMinBlockX()+x, y, chunk.getPos().getMinBlockZ()+z);
            if (chunk.getBlockState(pos).isAir()) chunk.setBlockState(pos, Blocks.LAVA.defaultBlockState(), false);
        }
    }

    @Override public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState state) {
        Grid grid = regions.noise.grid(x >> 4, z >> 4);
        for (int y = Math.min(level.getMaxBuildHeight(), getGenDepth()) - 1; y >= Math.max(0, level.getMinBuildHeight()); y--)
            if (type.isOpaque().test(raw(grid, x & 15, y, z & 15))) return y + 1;
        return level.getMinBuildHeight();
    }

    @Override public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState state) {
        Grid grid = regions.noise.grid(x >> 4, z >> 4);
        BlockState[] column = new BlockState[256];
        for (int y = 0; y < column.length; y++) column[y] = raw(grid, x & 15, y, z & 15);
        return new NoiseColumn(0, column);
    }

    @Override public void spawnOriginalMobs(WorldGenRegion world) {
        var cp = world.getCenter();
        var random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setDecorationSeed(world.getSeed(), cp.getMinBlockX(), cp.getMinBlockZ());
        var biome = world.getBiome(cp.getWorldPosition().atY(world.getMaxBuildHeight() - 1));
        NaturalSpawner.spawnMobsForChunkGeneration(world, biome, cp, random);
    }

    @Override public void addDebugScreenInfo(List<String> lines, RandomState random, BlockPos pos) {
        lines.add("AbyssalCraft / " + GatewayRoute.WORLDS.get(realm));
    }
}
