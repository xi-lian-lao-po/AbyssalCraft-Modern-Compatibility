package com.hp.compat.mod_abyssalcraft_modern_compat.mixin;

import com.hp.compat.mod_abyssalcraft_modern_compat.DarklandsPlacement;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.LevelLoadListener;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.ServerLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = MinecraftServer.class, remap = false)
abstract class InitialSpawnMixin {
    @ModifyVariable(method = "setInitialSpawn", at = @At("STORE"), ordinal = 0, require = 1, remap = false)
    private static ChunkPos abyssalcraftCompat$initialSpawn(ChunkPos start, ServerLevel world, ServerLevelData data,
                                                          boolean bonus, boolean debug, LevelLoadListener listener) {
        return DarklandsPlacement.spawn(start, world);
    }
}
