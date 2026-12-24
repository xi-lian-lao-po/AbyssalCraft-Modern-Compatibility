package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.model.SquidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;

final class CoralSquidRenderer extends SquidRenderer<CoralSquid> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/coraliumsquid.png");

    CoralSquidRenderer(EntityRendererProvider.Context context) {
        super(context, new SquidModel<>(context.bakeLayer(ModelLayers.SQUID)));
    }

    @Override public ResourceLocation getTextureLocation(CoralSquid entity) { return SKIN; }
}
