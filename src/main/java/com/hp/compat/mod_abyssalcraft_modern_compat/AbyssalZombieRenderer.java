package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.monster.zombie.AbstractZombieModel;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.resources.Identifier;

final class AbyssalZombieRenderer extends HumanoidMobRenderer<AbyssalZombie, ZombieRenderState, AbyssalZombieRenderer.Model> {
    static final class Model extends AbstractZombieModel<ZombieRenderState> {
        Model(ModelPart part) { super(part); }
    }
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/abyssal_zombie.png");
    AbyssalZombieRenderer(EntityRendererProvider.Context ctx) {
        // 原包 abyssal_zombie.png 为 64x32 旧版二比一布局，需按 64x32 网格烘焙以避免四肢 UV 越界。
        super(ctx, new Model(legacyLayer().bakeRoot()),
                new Model(legacyLayer().apply(HumanoidModel.BABY_TRANSFORMER).bakeRoot()), 0.5F);
        addLayer(new HumanoidArmorLayer<>(this,
                ArmorModelSet.bake(ModelLayers.ZOMBIE_ARMOR, ctx.getModelSet(), Model::new),
                ArmorModelSet.bake(ModelLayers.ZOMBIE_BABY_ARMOR, ctx.getModelSet(), Model::new),
                ctx.getEquipmentRenderer()));
    }
    private static LayerDefinition legacyLayer() {
        return LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 32);
    }
    @Override public ZombieRenderState createRenderState() { return new ZombieRenderState(); }
    @Override public void extractRenderState(AbyssalZombie entity, ZombieRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.isAggressive = entity.isAggressive();
    }
    @Override public Identifier getTextureLocation(ZombieRenderState state) { return TEXTURE; }
}
