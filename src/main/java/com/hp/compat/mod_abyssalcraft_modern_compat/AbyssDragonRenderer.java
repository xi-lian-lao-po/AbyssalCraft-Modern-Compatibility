package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

final class AbyssDragonRenderer extends EntityRenderer<AbyssDragon, AbyssDragonRenderer.State> {
    private final RenderType normal, eyes, dying, decal;
    private final ModelPart body, neck, head, jaw;
    private final Side left, right;

    static final class State extends EntityRenderState {
        boolean boss;
        float deathTime;
        float cycle;
        boolean hurt;
        final double[] yawHistory = new double[24];
        final double[] heightHistory = new double[24];
        @Nullable Vec3 beamOffset;
    }

    AbyssDragonRenderer(EntityRendererProvider.Context context, boolean boss) {
        super(context);
        shadowRadius = boss ? .9F : 0;
        String path = "textures/model/" + (boss ? "boss/dragonboss" : "elite/dragonminion");
        var skin = Identifier.fromNamespaceAndPath(Catalog.NS, path + ".png");
        normal = boss ? RenderTypes.entityCutout(skin) : RenderTypes.entityTranslucent(skin);
        eyes = ClientPalette.eyes(Identifier.fromNamespaceAndPath(Catalog.NS, path + "_eyes.png"));
        dying = boss ? RenderTypes.entityCutoutDissolve(skin, Identifier.fromNamespaceAndPath(Catalog.NS, path + "_exploding.png")) : null;
        decal = RenderTypes.entityCutout(skin);
        var mesh = context.bakeLayer(ModelLayers.ENDER_DRAGON);
        head = mesh.getChild("head");
        jaw = head.getChild("jaw");
        neck = mesh.getChild("neck");
        body = mesh.getChild("body");
        left = new Side(mesh, "left_", -1);
        right = new Side(mesh, "right_", 1);
    }
    @Override public State createRenderState() { return new State(); }
    @Override public void extractRenderState(AbyssDragon mob, State state, float partial) {
        super.extractRenderState(mob, state, partial);
        state.boss = mob.boss;
        state.deathTime = mob.deathTime > 0 ? mob.deathTime + partial : 0;
        state.cycle = Mth.lerp(partial, mob.previousFlap, mob.flap) * Mth.TWO_PI;
        state.hurt = mob.hurtTime > 0;
        for (int i = 0; i < 24; i++) {
            state.yawHistory[i] = mob.yawAt(i, partial);
            state.heightHistory[i] = mob.heightAt(i, partial);
        }
        Entity other = mob.beamEnd();
        if (mob.boss && other instanceof AbyssDragon.Spectral) {
            float bob = Mth.sin(partial * .2F) * .5F + .5F;
            bob = (bob * bob + bob) * .2F;
            state.beamOffset = other.position().subtract(mob.getPosition(partial)).add(0, -1 + bob, 0);
        } else {
            state.beamOffset = null;
        }
    }
    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-(float)state.yawHistory[7]));
        pose.mulPose(Axis.XP.rotationDegrees((float)(state.heightHistory[5] - state.heightHistory[10]) * 10));
        pose.translate(0, 0, 1);
        if (state.deathTime > 0)
            pose.mulPose(Axis.ZP.rotationDegrees(90 * Math.min(1, Mth.sqrt((state.deathTime - 1) / 20 * 1.6F))));
        float scale = state.boss ? 1.5F : .5F;
        pose.scale(-scale, -scale, scale);
        pose.translate(0, -1.501F, 0);
        float cycle = state.cycle;
        float lift = Mth.sin(cycle - 1) + 1;
        lift = (lift * lift + 2 * lift) * .05F;
        pose.translate(0, lift - 2, -3);
        pose.mulPose(Axis.XP.rotationDegrees(lift * 2));
        if (!state.isInvisible) {
            boolean explode = state.boss && state.deathTime > 0;
            float finalLift = lift;
            if (explode) {
                float alpha = state.deathTime / 200F;
                collector.submitCustomGeometry(pose, dying, (entry, out) ->
                        draw(state, finalLift, entry, out, state.lightCoords, OverlayTexture.NO_OVERLAY, alpha));
            }
            int bodyOverlay = OverlayTexture.pack(0, state.hurt);
            collector.submitCustomGeometry(pose, explode ? decal : normal, (entry, out) ->
                    draw(state, finalLift, entry, out, state.lightCoords, bodyOverlay, 1));
            collector.order(1).submitCustomGeometry(pose, eyes, (entry, out) ->
                    draw(state, finalLift, entry, out, 15728640, OverlayTexture.NO_OVERLAY, 1));
        }
        pose.popPose();
        if (state.beamOffset != null) {
            EnderDragonRenderer.submitCrystalBeams((float)state.beamOffset.x, (float)state.beamOffset.y, (float)state.beamOffset.z,
                    state.ageInTicks, pose, collector, state.lightCoords);
        }
        super.submit(state, pose, collector, camera);
    }
    private static float turn(double value) { return (float)Mth.wrapDegrees(value); }
    private void draw(State state, float lift, PoseStack.Pose entry, VertexConsumer out, int light, int overlay, float alpha) {
        var pose = new PoseStack();
        pose.last().pose().set(entry.pose());
        pose.last().normal().set(entry.normal());
        float cycle = state.cycle;
        jaw.xRot = (Mth.sin(cycle) + 1) * .2F;
        left.flap(cycle, lift);
        right.flap(cycle, lift);
        float bend = turn(state.yawHistory[5] - state.yawHistory[10]);
        float middle = turn(state.yawHistory[5] + bend / 2);
        int tint = ARGB.color(Mth.clamp(Math.round(alpha * 255F), 0, 255), 255, 255, 255);
        for (int end = 0; end < 2; end++) {
            boolean tail = end == 1;
            int pivot = tail ? 11 : 6;
            double baseYaw = state.yawHistory[pivot], baseY = state.heightHistory[pivot];
            float x = 0, y = tail ? 10 : 20, z = tail ? 60 : -12, wave = 0;
            for (int i = 0; i < (tail ? 12 : 5); i++) {
                int frame = tail ? 12 + i : 5 - i;
                double direction = state.yawHistory[frame];
                float phase = i * .45F + cycle;
                wave = tail ? wave + Mth.sin(phase) * .05F : Mth.cos(phase) * .15F;
                neck.setPos(x, y, z);
                neck.yRot = (turn(direction - baseYaw) * 1.5F + (tail ? 180 : 0)) * Mth.DEG_TO_RAD;
                neck.xRot = wave + (float)(state.heightHistory[frame] - baseY) * Mth.DEG_TO_RAD * 7.5F;
                neck.zRot = turn(direction - middle) * Mth.DEG_TO_RAD * (tail ? 1.5F : -1.5F);
                neck.render(pose, out, light, overlay, tint);
                float horizontal = Mth.cos(neck.xRot) * 10;
                x -= Mth.sin(neck.yRot) * horizontal;
                y += Mth.sin(neck.xRot) * 10;
                z -= Mth.cos(neck.yRot) * horizontal;
            }
            if (tail) break;
            head.setPos(x, y, z);
            head.yRot = turn(state.yawHistory[0] - baseYaw) * Mth.DEG_TO_RAD;
            head.zRot = -turn(state.yawHistory[0] - middle) * Mth.DEG_TO_RAD;
            head.render(pose, out, light, overlay, tint);
            pose.pushPose();
            pose.translate(0, 1, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(-bend * 1.5F));
            pose.translate(0, -1, 0);
            body.render(pose, out, light, overlay, tint);
            left.draw(pose, out, light, overlay, tint);
            right.draw(pose, out, light, overlay, tint);
            pose.popPose();
        }
    }
    private static final class Side {
        private final ModelPart wing, tip, fore, foreLeg, foreFoot, hind, hindLeg, hindFoot;
        private final int sign;
        Side(ModelPart mesh, String prefix, int sign) {
            this.sign = sign;
            wing = mesh.getChild(prefix + "wing");
            tip = wing.getChild(prefix + "wing_tip");
            fore = mesh.getChild(prefix + "front_leg");
            foreLeg = fore.getChild(prefix + "front_leg_tip");
            foreFoot = foreLeg.getChild(prefix + "front_foot");
            hind = mesh.getChild(prefix + "hind_leg");
            hindLeg = hind.getChild(prefix + "hind_leg_tip");
            hindFoot = hindLeg.getChild(prefix + "hind_foot");
        }
        void flap(float phase, float lift) {
            wing.xRot = .125F - Mth.cos(phase) * .2F;
            wing.yRot = sign * .25F;
            wing.zRot = sign * (Mth.sin(phase) + .125F) * .8F;
            tip.zRot = -sign * (Mth.sin(phase + 2) + .5F) * .75F;
            hind.xRot = 1 + lift * .1F;
            hindLeg.xRot = .5F + lift * .1F;
            hindFoot.xRot = foreFoot.xRot = .75F + lift * .1F;
            fore.xRot = 1.3F + lift * .1F;
            foreLeg.xRot = -.5F - lift * .1F;
        }
        void draw(PoseStack pose, VertexConsumer out, int light, int overlay, int tint) {
            wing.render(pose, out, light, overlay, tint);
            fore.render(pose, out, light, overlay, tint);
            hind.render(pose, out, light, overlay, tint);
        }
    }
}
