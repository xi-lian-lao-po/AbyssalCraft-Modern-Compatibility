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

final class AbyssalZombieRenderer extends HumanoidMobRenderer<AbyssalZombie, AbyssalZombieRenderer.Model> {
    static final class Model extends AbstractZombieModel<AbyssalZombie> {
        Model(ModelPart part) { super(part); }
        @Override public boolean isAggressive(AbyssalZombie zombie) { return zombie.isAggressive(); }
    }
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/abyssal_zombie.png");
    AbyssalZombieRenderer(EntityRendererProvider.Context ctx) {
        // 原包 abyssal_zombie.png 为 64x32 旧版二比一布局，按 64x32 网格烘焙以避免四肢 UV 越界。
        super(ctx, new Model(LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 32).bakeRoot()), 0.5F);
        addLayer(new HumanoidArmorLayer<>(this, new Model(ctx.bakeLayer(ModelLayers.ZOMBIE_INNER_ARMOR)),
                new Model(ctx.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR)), ctx.getModelManager()));
    }
    @Override public ResourceLocation getTextureLocation(AbyssalZombie mob) { return TEXTURE; }
}
