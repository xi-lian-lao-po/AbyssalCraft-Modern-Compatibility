package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class GoliathRenderer extends MobRenderer<SkeletonGoliath, GoliathRenderer.Model> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(Catalog.NS,
            "textures/model/elite/skeletongoliath.png");

    GoliathRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(), 0.5F);
        addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getItemInHandRenderer()));
    }
    @Override public ResourceLocation getTextureLocation(SkeletonGoliath entity) { return SKIN; }
    @Override protected void scale(SkeletonGoliath entity, PoseStack stack, float partial) { stack.scale(1.5F, 1.5F, 1.5F); }

    static final class Model extends HierarchicalModel<SkeletonGoliath> implements HeadedModel {
        private final ModelPart root = RemnantRenderer.bake("ModelSkeletonGoliath");
        private final ModelPart head = root.getChild("head");
        private final ModelPart left = root.getChild("leftarm"), right = root.getChild("rightarm");
        private final ModelPart leftLeg = root.getChild("leftleg"), rightLeg = root.getChild("rightleg");
        private final List<ModelPart> yawParts = new ArrayList<>(), pitchParts = new ArrayList<>();

        Model() {
            for (String name : List.of("shoulders", "spine", "sternum")) yawParts.add(root.getChild(name));
            for (String side : List.of("leftrib", "rightrib")) {
                for (int row = 1; row <= 6; row++) {
                    yawParts.add(root.getChild(side + row));
                    pitchParts.add(root.getChild(side + row + "2"));
                    yawParts.add(root.getChild(side + row + "3"));
                }
            }
        }
        @Override public ModelPart root() { return root; }
        @Override public ModelPart getHead() { return head; }
        @Override public void setupAnim(SkeletonGoliath mob, float stride, float weight, float age, float yaw, float pitch) {
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            float forward = Mth.cos(stride * 0.6662F), back = Mth.cos(stride * 0.6662F + Mth.PI);
            float seated = riding ? -0.62831855F : 0;
            rightLeg.xRot = riding ? -1.2566371F : forward * 1.4F * weight;
            leftLeg.xRot = riding ? -1.2566371F : back * 1.4F * weight;
            rightLeg.yRot = riding ? 0.31415927F : 0;
            leftLeg.yRot = -rightLeg.yRot;
            float twist = Mth.sin(Mth.sqrt(attackTime) * Mth.PI * 2) * 0.2F;
            for (var part : yawParts) part.yRot = twist;
            for (var part : pitchParts) part.xRot = twist;
            left.yRot = twist;
            right.yRot = twist * 3;
            left.xRot = forward * weight + seated + twist;
            float remaining = 1 - attackTime;
            remaining *= remaining;
            float arc = Mth.sin((1 - remaining * remaining) * Mth.PI);
            float swing = Mth.sin(attackTime * Mth.PI);
            right.xRot = back * weight + seated - (arc * 1.2F + swing * (0.7F - head.xRot) * 0.75F);
            left.zRot = 0;
            right.zRot = swing * -0.4F;
        }
    }
}
