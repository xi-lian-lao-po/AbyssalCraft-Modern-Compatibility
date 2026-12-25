package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

final class GoliathRenderer extends MobRenderer<SkeletonGoliath, GoliathRenderer.State, GoliathRenderer.Model> {
    private static final Identifier SKIN = Identifier.fromNamespaceAndPath(Catalog.NS,
            "textures/model/elite/skeletongoliath.png");

    static final class State extends LivingEntityRenderState {
        float attackTime;
        boolean riding;
    }

    GoliathRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(), 0.5F);
        addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getPlayerSkinRenderCache()));
    }
    @Override public State createRenderState() { return new State(); }
    @Override public void extractRenderState(SkeletonGoliath entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.attackTime = entity.getAttackAnim(partialTicks);
        state.riding = entity.isPassenger();
    }
    @Override public Identifier getTextureLocation(State state) { return SKIN; }
    @Override protected void scale(State state, PoseStack stack) { stack.scale(1.5F, 1.5F, 1.5F); }

    static final class Model extends EntityModel<State> implements HeadedModel {
        private final ModelPart head = root.getChild("head");
        private final ModelPart left = root.getChild("leftarm"), right = root.getChild("rightarm");
        private final ModelPart leftLeg = root.getChild("leftleg"), rightLeg = root.getChild("rightleg");
        private final List<ModelPart> yawParts = new ArrayList<>(), pitchParts = new ArrayList<>();

        Model() {
            super(RemnantRenderer.bake("ModelSkeletonGoliath"));
            for (String name : List.of("shoulders", "spine", "sternum")) yawParts.add(root.getChild(name));
            for (String side : List.of("leftrib", "rightrib")) {
                for (int row = 1; row <= 6; row++) {
                    yawParts.add(root.getChild(side + row));
                    pitchParts.add(root.getChild(side + row + "2"));
                    yawParts.add(root.getChild(side + row + "3"));
                }
            }
        }
        @Override public ModelPart getHead() { return head; }
        @Override public void setupAnim(State mob) {
            super.setupAnim(mob);
            float stride = mob.walkAnimationPos, weight = mob.walkAnimationSpeed, attackTime = mob.attackTime;
            head.yRot = mob.yRot * Mth.DEG_TO_RAD;
            head.xRot = mob.xRot * Mth.DEG_TO_RAD;
            float forward = Mth.cos(stride * 0.6662F), back = Mth.cos(stride * 0.6662F + Mth.PI);
            float seated = mob.riding ? -0.62831855F : 0;
            rightLeg.xRot = mob.riding ? -1.2566371F : forward * 1.4F * weight;
            leftLeg.xRot = mob.riding ? -1.2566371F : back * 1.4F * weight;
            rightLeg.yRot = mob.riding ? 0.31415927F : 0;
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
