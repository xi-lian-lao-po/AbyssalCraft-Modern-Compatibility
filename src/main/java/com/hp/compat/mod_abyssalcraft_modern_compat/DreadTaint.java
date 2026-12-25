package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;

final class DreadTaint {
    private static ResourceKey<Biome> key(String id) {
        return ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(Catalog.NS, id));
    }
    private static final ResourceKey<Biome> DREAD = key("dreadlands");
    private static final Set<ResourceKey<Biome>> PROTECTED = Set.of(DREAD, key("dreadlands_forest"),
            key("dreadlands_mountains"), key("purified_dreadlands"), key("purged"));

    static void spread(ServerLevel world, BlockPos center, int before, int after) {
        var target = world.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(DREAD);
        int x0 = QuartPos.fromBlock(center.getX() - before), x1 = QuartPos.fromBlock(center.getX() + after);
        int z0 = QuartPos.fromBlock(center.getZ() - before), z1 = QuartPos.fromBlock(center.getZ() + after);
        List<ChunkAccess> changed = new ArrayList<>(4);
        for (int cx = QuartPos.toSection(x0); cx <= QuartPos.toSection(x1); cx++)
            for (int cz = QuartPos.toSection(z0); cz <= QuartPos.toSection(z1); cz++) {
                var chunk = world.getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) continue;
                int columns = 0;
                for (int x = Math.max(x0, cx * 4); x <= Math.min(x1, cx * 4 + 3); x++)
                    for (int z = Math.max(z0, cz * 4); z <= Math.min(z1, cz * 4 + 3); z++) {
                        if (!protectedBiome(chunk.getNoiseBiome(x, 0, z))) columns |= bit(x, z);
                    }
                if (columns == 0) continue;
                int mask = columns;
                chunk.fillBiomesFromNoise((x, y, z, sampler) -> {
                    var current = chunk.getNoiseBiome(x, y, z);
                    return (mask & bit(x, z)) != 0 && !protectedBiome(current) ? target : current;
                }, world.getChunkSource().randomState().sampler());
                chunk.setUnsaved(true);
                changed.add(chunk);
            }
        if (!changed.isEmpty()) world.getChunkSource().chunkMap.resendBiomesForChunks(changed);
    }

    private static boolean protectedBiome(Holder<Biome> biome) {
        return biome.unwrapKey().map(PROTECTED::contains).orElse(true);
    }
    private static int bit(int x, int z) { return 1 << ((x & 3) + (z & 3) * 4); }
}
