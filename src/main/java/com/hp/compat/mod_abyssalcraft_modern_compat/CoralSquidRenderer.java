package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.model.animal.squid.SquidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SquidRenderer;
import net.minecraft.client.renderer.entity.state.SquidRenderState;
import net.minecraft.resources.Identifier;

final class CoralSquidRenderer extends SquidRenderer<CoralSquid> {
    private static final Identifier SKIN = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/coraliumsquid.png");

    CoralSquidRenderer(EntityRendererProvider.Context context) {
        super(context, new SquidModel(context.bakeLayer(ModelLayers.SQUID)),
                new SquidModel(context.bakeLayer(ModelLayers.SQUID_BABY)));
    }

    @Override public Identifier getTextureLocation(SquidRenderState state) { return SKIN; }
}
