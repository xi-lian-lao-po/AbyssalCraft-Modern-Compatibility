package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

final class SacthothRenderer extends MobRenderer<Sacthoth, SacthothRenderer.State, SacthothRenderer.Body> {
    private static final Identifier SKIN = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/boss/sacthoth.png");
    private final ItemModelResolver items;
    private ItemStack blade;

    static final class State extends LivingEntityRenderState {
        final ItemStackRenderState sword = new ItemStackRenderState();
        float opacity;
        float attackTime;
        int entityId;
        boolean alive;
        boolean riding;
    }

    SacthothRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Body(), 0);
        items = ctx.getItemModelResolver();
        addLayer(new RenderLayer<>(this) {
            @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yaw, float pitch) {
                if (!state.alive || state.isInvisible || state.sword.isEmpty()) return;
                pose.pushPose();
                getParentModel().left.translateAndRotate(pose);
                pose.mulPose(Axis.XP.rotationDegrees(-90));
                pose.scale(1.2F, 1.2F, 1.2F);
                pose.translate(-.125, .325, .825);
                state.sword.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
                pose.popPose();
            }
        });
    }
    @Override public State createRenderState() { return new State(); }
    @Override public void extractRenderState(Sacthoth entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.opacity = entity.getLightLevelDependentMagicValue();
        state.attackTime = entity.getAttackAnim(partialTicks);
        state.entityId = entity.getId();
        state.alive = entity.isAlive();
        state.riding = entity.isPassenger();
        if (state.alive && !state.isInvisible) {
            if (blade == null) blade = new ItemStack(Materials.items.get("soulreaper").get());
            items.updateForLiving(state.sword, blade, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, entity);
        } else state.sword.clear();
    }
    @Override public Identifier getTextureLocation(State state) { return SKIN; }
    @Override protected int getModelTint(State state) {
        return ARGB.color(Mth.clamp(Math.round(state.opacity * 255), 0, 255), 255, 255, 255);
    }

    static final class Body extends EntityModel<State> {
        private final ModelPart head = root.getChild("head"), body = root.getChild("body");
        private final ModelPart left = root.getChild("leftarm1"), right = root.getChild("rightarm1");
        private final ModelPart leftLeg = root.getChild("leftleg"), rightLeg = root.getChild("rightleg");
        private final ModelPart[] tentacles = new ModelPart[5];
        Body() {
            super(RemnantRenderer.bake("ModelSacthoth"), texture -> RenderTypes.entityTranslucent(texture, true));
            for (int i = 0; i < tentacles.length; i++) tentacles[i] = RemnantRenderer.find(root, "tentacle" + (i + 1));
        }
        @Override public void setupAnim(State mob) {
            super.setupAnim(mob);
            float stride = mob.walkAnimationPos, weight = mob.walkAnimationSpeed, attackTime = mob.attackTime;
            head.yRot = mob.yRot * Mth.DEG_TO_RAD;
            head.xRot = mob.xRot * Mth.DEG_TO_RAD;
            for (int i = 0; i < tentacles.length; i++) {
                float phase = mob.ageInTicks * (.01F * Math.min(i + 1, 4) * (mob.entityId % 10));
                tentacles[i].xRot = Mth.sin(phase) * 4.5F * Mth.DEG_TO_RAD;
                tentacles[i].yRot = 0;
                tentacles[i].zRot = Mth.cos(phase) * 2.5F * Mth.DEG_TO_RAD;
            }
            float a = Mth.cos(stride * .6662F) * weight;
            float b = Mth.cos(stride * .6662F + Mth.PI) * weight;
            leftLeg.xRot = mob.riding ? -1.2566371F : b * 1.4F;
            rightLeg.xRot = mob.riding ? -1.2566371F : a * 1.4F;
            leftLeg.yRot = mob.riding ? .31415927F : 0;
            rightLeg.yRot = -leftLeg.yRot;
            float turn = attackTime > 0 ? Mth.sin(Mth.sqrt(weight) * 2 * Mth.PI) * .2F : 0;
            body.yRot = right.yRot = turn;
            left.yRot = turn * 3;
            right.xRot = b - (mob.riding ? .62831855F : 0);
            right.zRot = 0;
            left.xRot = a * .5F - .31415927F - (mob.riding ? .62831855F : 0) + turn;
            left.zRot = 0;
            if (attackTime > 0) {
                float t = 1 - attackTime;
                float swing = Mth.sin(attackTime * Mth.PI);
                left.xRot -= Mth.sin((1 - t * t * t * t) * Mth.PI) * 1.2F + swing * (.7F - head.xRot) * .75F;
                left.zRot = -.4F * swing;
            }
        }
    }
}
