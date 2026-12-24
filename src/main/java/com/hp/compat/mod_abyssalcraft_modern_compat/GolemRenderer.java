package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class GolemRenderer<T extends Golem> extends HumanoidMobRenderer<T, HumanoidModel<T>> {
    private final ResourceLocation skin;
    GolemRenderer(EntityRendererProvider.Context context, boolean dreaded) {
        super(context, new HumanoidModel<>(LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 32).bakeRoot()), .5F);
        skin = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/" + (dreaded ? "dread" : "aby") + "_warden.png");
    }
    @Override public ResourceLocation getTextureLocation(T mob) { return skin; }

    static final class Dreadling extends MobRenderer<Golem.Dreadling, Body> {
        private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/dreadling.png");
        Dreadling(EntityRendererProvider.Context context) {
            super(context, new Body(), .5F);
            addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getItemInHandRenderer()));
        }
        @Override public ResourceLocation getTextureLocation(Golem.Dreadling mob) { return SKIN; }
    }
    static final class Body extends HierarchicalModel<Golem.Dreadling> implements HeadedModel {
        private final ModelPart root = RemnantRenderer.bake("ModelDreadling");
        private final ModelPart head = root.getChild("head"), right = root.getChild("rightarm"), left = root.getChild("leftarm");
        @Override public ModelPart root() { return root; }
        @Override public ModelPart getHead() { return head; }
        @Override public void setupAnim(Golem.Dreadling mob, float step, float weight, float age, float yaw, float pitch) {
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            right.xRot = Mth.cos(step * .6662F + Mth.PI) * weight;
            left.xRot = Mth.cos(step * .6662F) * weight;
            right.zRot = left.zRot = 0;
        }
    }
}
