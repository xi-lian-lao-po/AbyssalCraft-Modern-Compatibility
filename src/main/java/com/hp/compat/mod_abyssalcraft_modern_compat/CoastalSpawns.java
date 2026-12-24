package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.*;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ModifiableBiomeInfo;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

record CoastalSpawns() implements BiomeModifier {
    private static final Codec<CoastalSpawns> CODEC = Codec.unit(new CoastalSpawns());
    static void register(IEventBus bus) {
        var serializers = DeferredRegister.create(ForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, Catalog.NS);
        serializers.register("coastal_spawns", () -> CODEC);
        serializers.register(bus);
    }
    @Override public Codec<CoastalSpawns> codec() { return CODEC; }
    @Override public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase != Phase.ADD || biome.is(Biomes.MUSHROOM_FIELDS)) return;
        boolean defaults = SurfaceOres.spec == null || !SurfaceOres.spec.isLoaded();
        if (matches(biome, defaults || AbyssalMobs.ghoulDictionary.get())) builder.getMobSpawnSettings().addSpawn(
                MobCategory.MONSTER, new MobSpawnSettings.SpawnerData(AbyssalMobs.DEPTHS.get(), 10, 1, 3));
        if (matches(biome, defaults || AbyssalMobs.dictionary.get())) builder.getMobSpawnSettings().addSpawn(
                MobCategory.MONSTER, new MobSpawnSettings.SpawnerData(AbyssalMobs.ZOMBIE.get(), 10, 1, 3));
    }

    private static boolean matches(Holder<Biome> biome, boolean dictionary) {
        return dictionary ? biome.is(Tags.Biomes.IS_WATER) || biome.is(BiomeTags.IS_BEACH)
                || biome.is(Tags.Biomes.IS_SWAMP) || biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER)
                : biome.is(Biomes.OCEAN) || biome.is(Biomes.DEEP_OCEAN) || biome.is(Biomes.FROZEN_OCEAN)
                || biome.is(Biomes.RIVER) || biome.is(Biomes.FROZEN_RIVER) || biome.is(Biomes.BEACH)
                || biome.is(Biomes.SNOWY_BEACH) || biome.is(Biomes.STONY_SHORE) || biome.is(Biomes.SWAMP);
    }
}
