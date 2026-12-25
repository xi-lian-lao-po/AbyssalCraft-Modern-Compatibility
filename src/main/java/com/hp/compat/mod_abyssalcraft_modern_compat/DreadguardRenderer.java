package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.model.AbstractZombieModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

final class DreadguardRenderer extends HumanoidMobRenderer<Dreadguard, DreadguardRenderer.Model> {
    static final class Model extends AbstractZombieModel<Dreadguard> {
        Model(ModelPart part) { super(part); }
        @Override public boolean isAggressive(Dreadguard zombie) { return zombie.isAggressive(); }
    }
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/elite/dread_guard.png");
    DreadguardRenderer(EntityRendererProvider.Context ctx) {
        // 原包 dread_guard.png 为 128x64 二比一旧版人形贴图布局，按 64x32 UV 比例烘焙。
        super(ctx, new Model(LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 32).bakeRoot()), 0.5F);
        addLayer(new HumanoidArmorLayer<>(this, new Model(ctx.bakeLayer(ModelLayers.ZOMBIE_INNER_ARMOR)),
                new Model(ctx.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR)), ctx.getModelManager()));
    }
    @Override protected void scale(Dreadguard guard, com.mojang.blaze3d.vertex.PoseStack pose, float tick) {
        pose.scale(1.5F, 1.5F, 1.5F);
    }
    @Override public ResourceLocation getTextureLocation(Dreadguard mob) { return TEXTURE; }
}
