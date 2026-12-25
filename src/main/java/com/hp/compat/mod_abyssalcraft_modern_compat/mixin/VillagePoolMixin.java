package com.hp.compat.mod_abyssalcraft_modern_compat.mixin;

import com.hp.compat.mod_abyssalcraft_modern_compat.VillagePalette;
import com.mojang.datafixers.util.Either;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value = SinglePoolElement.class, remap = false)
abstract class VillagePoolMixin {
    @Unique private boolean abyssalcraftCompat$village;

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void abyssalcraftCompat$identify(Either<ResourceLocation, StructureTemplate> template,
            Holder<StructureProcessorList> processors, StructureTemplatePool.Projection projection,
            Optional<LiquidSettings> liquidSettings, CallbackInfo callback) {
        abyssalcraftCompat$village = template.left().filter(id -> id.getNamespace().equals("minecraft")
                && id.getPath().startsWith("village/")).isPresent();
    }

    @Inject(method = "getSettings", at = @At("RETURN"), remap = false)
    private void abyssalcraftCompat$materials(Rotation rotation, BoundingBox box, LiquidSettings liquidSettings,
            boolean jigsaws, CallbackInfoReturnable<StructurePlaceSettings> result) {
        if (abyssalcraftCompat$village) result.getReturnValue().addProcessor(VillagePalette.INSTANCE);
    }
}
