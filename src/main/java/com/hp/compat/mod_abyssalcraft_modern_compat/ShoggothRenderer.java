package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

final class ShoggothRenderer extends MobRenderer<Shoggoth, ShoggothRenderer.State, ShoggothRenderer.Body> {
    private static final List<String> FORMS = List.of("lesser", "abyssal", "dreaded", "omothol", "shadow");
    private static Identifier path(String form, String suffix) {
        return Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/shoggoth/" + form + "shoggoth" + suffix + ".png");
    }
    private static final List<Identifier> SKINS = FORMS.stream().map(n -> path(n, "")).toList();
    private static final List<RenderType> EYES = FORMS.stream().map(n -> ClientPalette.eyes(path(n, "_eyes"))).toList();

    static final class State extends LivingEntityRenderState {
        int variant;
        float brightness = 1F;
        float attackTime;
    }

    ShoggothRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Body(), 1.6F);
        addLayer(new RenderLayer<>(this) {
            @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yaw, float pitch) {
                if (Shoggoth.glowing.get()) collector.order(1).submitModel(getParentModel(), state, pose,
                        EYES.get(state.variant), 15728640, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
            }
        });
    }
    @Override public State createRenderState() { return new State(); }
    @Override public void extractRenderState(Shoggoth mob, State state, float partialTicks) {
        super.extractRenderState(mob, state, partialTicks);
        state.variant = mob.variant();
        state.brightness = mob.variant() == 4 ? mob.getLightLevelDependentMagicValue() : 1F;
        state.attackTime = mob.getAttackAnim(partialTicks);
    }
    @Override public Identifier getTextureLocation(State state) { return SKINS.get(state.variant); }
    @Override protected @Nullable RenderType getRenderType(State state, boolean visible, boolean translucent, boolean glowing) {
        if (visible && state.variant == 4) return RenderTypes.entityTranslucent(getTextureLocation(state));
        return super.getRenderType(state, visible, translucent, glowing);
    }
    @Override protected void scale(State state, PoseStack pose) {
        float scale = state.isBaby ? .75F : 1.5F;
        pose.scale(scale, scale, scale);
        pose.translate(0, state.isBaby ? .5F : -.5F, .5F);
    }
    @Override protected int getModelTint(State state) {
        return ARGB.color(Mth.clamp(Math.round(state.brightness * 255), 0, 255), 255, 255, 255);
    }

    static final class Body extends EntityModel<State> {
        private static final float[][] PITCH = {
                {-.13962634F, -.41887903F, -.13962634F}, {-.5235988F, -.2443461F, .15707964F},
                {-.7330383F, -.41887903F, -.13962634F}};
        private static final float[] RATE = {.25F, .23F, .27F};
        private final ModelPart head = part("headJoint");
        private final ModelPart[] top = new ModelPart[3], bottom = new ModelPart[3];
        private final ModelPart[] tail = chain("tail01", "", 5);
        private final Side left = new Side("l", 1), right = new Side("r", -1);
        Body() {
            super(RemnantRenderer.bake("ModelLesserShoggoth"));
            for (int i = 0; i < 3; i++) {
                top[i] = part("mouth0" + (i + 1) + "Upper");
                bottom[i] = part("mouth0" + (i + 1) + "Lower");
            }
        }
        private ModelPart part(String name) { return RemnantRenderer.find(root, name); }
        private ModelPart[] chain(String prefix, String suffix, int count) {
            var parts = new ModelPart[count];
            for (int i = 0; i < count; i++) parts[i] = part(prefix + (char)('a' + i) + suffix);
            return parts;
        }
        @Override public void setupAnim(State mob) {
            super.setupAnim(mob);
            float walk = mob.walkAnimationPos, weight = mob.walkAnimationSpeed, age = mob.ageInTicks;
            head.yRot = mob.yRot * Mth.DEG_TO_RAD;
            head.xRot = mob.xRot * Mth.DEG_TO_RAD;
            for (int i = 0; i < 3; i++) {
                float open = Mth.cos(age * RATE[i]) * .2F;
                top[i].xRot = .25F - open;
                bottom[i].xRot = .2617994F + (open + .25F) * 2;
                top[i].yRot = bottom[i].yRot = 0;
            }
            float gait = Mth.sin((walk * .4F + 2) * 1.5F) * .3F * weight * .3F;
            float sin = Mth.sin(age * .2F) * .3F, cos = Mth.cos(age * .2F) * .4F;
            float a = 1 - mob.attackTime;
            a *= a;
            float swing = Mth.sin(mob.attackTime * Mth.PI);
            float attack = Mth.sin((1 - a * a) * Mth.PI) * 1.2F + swing * (.7F - head.xRot) * .75F;
            ripple(tail, sin * .1F + gait * .4F);
            left.pose(gait, sin, cos, Mth.cos(walk * .6662F) * weight + attack, swing);
            right.pose(gait, sin, cos, Mth.cos(walk * .6662F + Mth.PI) * weight + attack, swing);
        }
        private static void ripple(ModelPart[] parts, float yaw) {
            parts[0].yRot = yaw;
            for (int i = 1; i < parts.length; i++) parts[i].yRot = parts[i - 1].yRot * (1.25F + i * .25F);
        }
        private final class Side {
            final int sign;
            final ModelPart[] hind1, hind2, hind3, arm, front, side, flank, rear;
            final ModelPart[][] back;
            Side(String id, int sign) {
                this.sign = sign;
                hind1 = chain(id + "HindTentacle01", "", 5);
                hind2 = chain(id + "HindTentacle02", "", 5);
                hind3 = chain(id + "HindTentacle03", "", 3);
                arm = chain(id + "Arm01", "", 4);
                front = chain(id + "BodyTentacle01", "", 3);
                side = chain(id + "BodyTentacle02", "", 3);
                flank = chain(id + "BodyTentacle03", "", 2);
                rear = chain(id + "BodyTentacle04", "", 2);
                back = new ModelPart[][]{chain(id + "BackTentacle01", "", 3),
                        chain(id + "BackTentacle02", "", 3), chain(id + "BackTentacle02", "_1", 3)};
            }
            void pose(float gait, float sin, float cos, float step, float swing) {
                float motion = sin * .05F + gait * .4F;
                hind1[0].yRot = motion + sign * .1F;
                hind1[1].yRot = hind1[0].yRot * 1.5F - sign * .1F;
                hind1[2].yRot = hind1[1].yRot * 1.75F - sign * .1F;
                hind1[3].yRot = hind1[2].yRot * 2;
                hind1[4].yRot = hind1[3].yRot * 2.25F;
                hind2[0].yRot = motion + sign * .3F;
                hind2[1].yRot = hind2[0].yRot * 1.5F - sign * .35F;
                hind2[2].yRot = hind2[1].yRot * 1.65F - sign * .2F;
                hind2[3].yRot = hind2[2].yRot * 1.8F - sign * .1F;
                hind2[4].yRot = hind2[3].yRot * 2.05F;
                hind3[0].yRot = motion + sign * .9F;
                hind3[1].yRot = hind3[0].yRot * 1.5F - sign * 1.7F;
                hind3[2].yRot = hind3[1].yRot * 1.75F + sign * .3F;
                for (int i = 0; i < 3; i++) {
                    ripple(back[i], sign * sin * .2F + gait * .5F);
                    float[] base = PITCH[sign > 0 || i == 0 ? i : 3 - i];
                    for (int k = 0; k < 3; k++) back[i][k].xRot = base[k] - cos * (.5F + k * .25F);
                }
                arm[0].xRot = -.2443461F + step;
                arm[0].yRot = sign * (sin * .1F - .3F);
                arm[1].yRot = arm[0].yRot * 1.5F + sign * .36F;
                arm[2].yRot = arm[1].yRot * 1.75F + sign * .2F;
                arm[3].yRot = arm[2].yRot * 2 + sign * .1F;
                front[0].xRot = .36651915F + step;
                front[0].yRot = sign * (sin * .1F - .78F);
                front[1].yRot = front[0].yRot * 1.5F + sign * 1.26F;
                front[2].yRot = front[1].yRot * 1.75F - sign * .1F;
                front[0].zRot = arm[0].zRot = sign * swing * .4F;
                ripple(side, sign * sin * .2F + gait);
                flank[0].yRot = -sign * sin * .3F + (sign > 0 ? -.35F : .33F) + gait;
                flank[1].yRot = flank[0].yRot * 1.5F + sign * .8F;
                ripple(rear, -sign * sin * .4F + (sign > 0 ? -.08F : .03F) + gait);
            }
        }
    }
}
