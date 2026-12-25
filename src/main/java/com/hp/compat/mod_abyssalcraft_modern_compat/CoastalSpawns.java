package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

record CoastalSpawns() implements BiomeModifier {
    private static final MapCodec<CoastalSpawns> CODEC = MapCodec.unit(new CoastalSpawns());
    static void register(IEventBus bus) {
        var serializers = DeferredRegister.create(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, Catalog.NS);
        serializers.register("coastal_spawns", () -> CODEC);
        serializers.register(bus);
    }
    @Override public MapCodec<CoastalSpawns> codec() { return CODEC; }
    @Override public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase != Phase.ADD || biome.is(Biomes.MUSHROOM_FIELDS)) return;
        boolean defaults = SurfaceOres.spec == null || !SurfaceOres.spec.isLoaded();
        if (biome.unwrapKey().map(k -> k.identifier().getNamespace().equals(Catalog.NS) && switch (k.identifier().getPath()) {
            case "abyssal_wastelands", "dreadlands", "purified_dreadlands", "dreadlands_mountains",
                    "dreadlands_forest", "omothol", "dark_realm" -> true;
            default -> false;
        }).orElse(false)) builder.getMobSpawnSettings().addSpawn(MobCategory.MONSTER, 3,
                new MobSpawnSettings.SpawnerData(AbyssalMobs.SHOGGOTH.get(), 1, 1));
        if ((defaults || !AbyssDragon.disableSpectral.get()) && biome.unwrapKey().map(k ->
                k.identifier().toString().equals(Catalog.PREFIX + "abyssal_wastelands")).orElse(false))
            builder.getMobSpawnSettings().addSpawn(MobCategory.MONSTER, 1,
                    new MobSpawnSettings.SpawnerData(AbyssalMobs.SPECTRAL.get(), 1, 1));
        int offspring = defaults ? 5 : AbyssalMobs.offspringWeight.get();
        boolean dense = biome.is(Biomes.DARK_FOREST) || biome.unwrapKey().map(k ->
                k.identifier().toString().equals(Catalog.PREFIX + "darklands_forest")).orElse(false);
        if (offspring > 0 && (dense || biome.is(Biomes.FOREST) || biome.is(Biomes.BIRCH_FOREST)
                || biome.is(Biomes.FLOWER_FOREST) || biome.is(Biomes.OLD_GROWTH_BIRCH_FOREST)
                || biome.is(Biomes.OLD_GROWTH_PINE_TAIGA) || biome.is(Biomes.OLD_GROWTH_SPRUCE_TAIGA)))
            builder.getMobSpawnSettings().addSpawn(MobCategory.MONSTER, dense ? offspring * 2 : offspring,
                    new MobSpawnSettings.SpawnerData(AbyssalMobs.OFFSPRING.get(), 1, 3));
        boolean nether = biome.is(BiomeTags.IS_NETHER);
        boolean disguised = biome.is(Biomes.TAIGA) || biome.is(Biomes.PLAINS) || biome.is(Biomes.FOREST)
                || biome.is(Biomes.SAVANNA) || biome.is(Biomes.BEACH) || biome.is(Biomes.WINDSWEPT_HILLS)
                || biome.is(Biomes.JUNGLE) || biome.is(Biomes.SAVANNA_PLATEAU) || biome.is(Biomes.SWAMP)
                || biome.is(Biomes.SNOWY_PLAINS) || biome.is(Biomes.BIRCH_FOREST) || biome.is(Biomes.DARK_FOREST);
        if (nether || disguised) {
            int weight = defaults ? 15 : (nether ? WarpedAnimal.demonWeight : WarpedAnimal.evilWeight).get();
            if (weight > 0) for (var species : WarpedAnimal.Species.values())
                builder.getMobSpawnSettings().addSpawn(MobCategory.MONSTER, weight,
                        new MobSpawnSettings.SpawnerData(AbyssalMobs.ANIMALS.get(species.id(nether)).get(), 1, 3));
        }
        if (matches(biome, defaults || AbyssalMobs.ghoulDictionary.get())) builder.getMobSpawnSettings().addSpawn(
                MobCategory.MONSTER, 10, new MobSpawnSettings.SpawnerData(AbyssalMobs.DEPTHS.get(), 1, 3));
        if (matches(biome, defaults || AbyssalMobs.dictionary.get())) builder.getMobSpawnSettings().addSpawn(
                MobCategory.MONSTER, 10, new MobSpawnSettings.SpawnerData(AbyssalMobs.ZOMBIE.get(), 1, 3));
    }

    private static boolean matches(Holder<Biome> biome, boolean dictionary) {
        return dictionary ? biome.is(Tags.Biomes.IS_AQUATIC) || biome.is(BiomeTags.IS_BEACH)
                || biome.is(Tags.Biomes.IS_SWAMP) || biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER)
                : biome.is(Biomes.OCEAN) || biome.is(Biomes.DEEP_OCEAN) || biome.is(Biomes.FROZEN_OCEAN)
                || biome.is(Biomes.RIVER) || biome.is(Biomes.FROZEN_RIVER) || biome.is(Biomes.BEACH)
                || biome.is(Biomes.SNOWY_BEACH) || biome.is(Biomes.STONY_SHORE) || biome.is(Biomes.SWAMP);
    }
}
