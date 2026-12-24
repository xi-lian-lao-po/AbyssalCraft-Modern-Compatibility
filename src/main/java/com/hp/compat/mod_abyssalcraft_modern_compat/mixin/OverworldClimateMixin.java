package com.hp.compat.mod_abyssalcraft_modern_compat.mixin;

import com.hp.compat.mod_abyssalcraft_modern_compat.DarklandsPlacement;
import java.util.function.Function;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MultiNoiseBiomeSourceParameterList.Preset.class, remap = false)
abstract class OverworldClimateMixin {
    @Inject(method = {"generateOverworldBiomes", "m_276781_"}, at = @At("RETURN"), cancellable = true, require = 1, remap = false)
    private static <T> void abyssalcraftCompat$addDarklands(Function<ResourceKey<Biome>, T> lookup,
                                                            CallbackInfoReturnable<Climate.ParameterList<T>> result) {
        var current = result.getReturnValue();
        var selected = DarklandsPlacement.apply(lookup, current);
        if (selected != current) result.setReturnValue(selected);
    }
}
