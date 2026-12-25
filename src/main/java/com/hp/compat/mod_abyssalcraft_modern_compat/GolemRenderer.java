package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

final class GolemRenderer<T extends Golem> extends HumanoidMobRenderer<T, HumanoidRenderState, HumanoidModel<HumanoidRenderState>> {
    private final Identifier skin;
    GolemRenderer(EntityRendererProvider.Context context, boolean dreaded) {
        super(context, new HumanoidModel<>(LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 32).bakeRoot()), .5F);
        skin = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/" + (dreaded ? "dread" : "aby") + "_warden.png");
    }
    @Override public HumanoidRenderState createRenderState() { return new HumanoidRenderState(); }
    @Override public Identifier getTextureLocation(HumanoidRenderState state) { return skin; }

    static final class Dreadling extends MobRenderer<Golem.Dreadling, LivingEntityRenderState, Body> {
        private static final Identifier SKIN = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/dreadling.png");
        Dreadling(EntityRendererProvider.Context context) {
            super(context, new Body(), .5F);
            addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getPlayerSkinRenderCache()));
        }
        @Override public LivingEntityRenderState createRenderState() { return new LivingEntityRenderState(); }
        @Override public Identifier getTextureLocation(LivingEntityRenderState state) { return SKIN; }
    }
    static final class Body extends EntityModel<LivingEntityRenderState> implements HeadedModel {
        private final ModelPart head = root.getChild("head");
        private final ModelPart right = root.getChild("rightarm");
        private final ModelPart left = root.getChild("leftarm");
        Body() { super(RemnantRenderer.bake("ModelDreadling")); }
        @Override public ModelPart getHead() { return head; }
        @Override public void setupAnim(LivingEntityRenderState state) {
            super.setupAnim(state);
            float step = state.walkAnimationPos, weight = state.walkAnimationSpeed;
            head.yRot = state.yRot * Mth.DEG_TO_RAD;
            head.xRot = state.xRot * Mth.DEG_TO_RAD;
            right.xRot = Mth.cos(step * .6662F + Mth.PI) * weight;
            left.xRot = Mth.cos(step * .6662F) * weight;
            right.zRot = left.zRot = 0;
        }
    }
}
