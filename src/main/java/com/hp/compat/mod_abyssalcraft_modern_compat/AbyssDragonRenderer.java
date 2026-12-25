package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

final class AbyssDragonRenderer extends EntityRenderer<AbyssDragon> {
    private final ResourceLocation skin;
    private final RenderType normal, eyes, dying, decal;
    private final ModelPart body, neck, head, jaw;
    private final Side left, right;
    AbyssDragonRenderer(EntityRendererProvider.Context context, boolean boss) {
        super(context);
        shadowRadius = boss ? .9F : 0;
        String path = "textures/model/" + (boss ? "boss/dragonboss" : "elite/dragonminion");
        skin = ResourceLocation.fromNamespaceAndPath(Catalog.NS, path + ".png");
        normal = boss ? RenderType.entityCutoutNoCull(skin) : RenderType.entityTranslucent(skin);
        eyes = RenderType.eyes(ResourceLocation.fromNamespaceAndPath(Catalog.NS, path + "_eyes.png"));
        dying = boss ? RenderType.dragonExplosionAlpha(ResourceLocation.fromNamespaceAndPath(Catalog.NS, path + "_exploding.png")) : null;
        decal = RenderType.entityDecal(skin);
        var mesh = context.bakeLayer(ModelLayers.ENDER_DRAGON);
        head = mesh.getChild("head");
        jaw = head.getChild("jaw");
        neck = mesh.getChild("neck");
        body = mesh.getChild("body");
        left = new Side(mesh, "left_", -1);
        right = new Side(mesh, "right_", 1);
    }
    @Override public ResourceLocation getTextureLocation(AbyssDragon mob) { return skin; }
    @Override public void render(AbyssDragon mob, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-(float)mob.yawAt(7, partial)));
        pose.mulPose(Axis.XP.rotationDegrees((float)(mob.heightAt(5, partial) - mob.heightAt(10, partial)) * 10));
        pose.translate(0, 0, 1);
        if (mob.deathTime > 0)
            pose.mulPose(Axis.ZP.rotationDegrees(90 * Math.min(1, Mth.sqrt((mob.deathTime + partial - 1) / 20 * 1.6F))));
        float scale = mob.boss ? 1.5F : .5F;
        pose.scale(-scale, -scale, scale);
        pose.translate(0, -1.501F, 0);
        float cycle = Mth.lerp(partial, mob.previousFlap, mob.flap) * Mth.TWO_PI;
        jaw.xRot = (Mth.sin(cycle) + 1) * .2F;
        float lift = Mth.sin(cycle - 1) + 1;
        lift = (lift * lift + 2 * lift) * .05F;
        pose.translate(0, lift - 2, -3);
        pose.mulPose(Axis.XP.rotationDegrees(lift * 2));
        left.flap(cycle, lift);
        right.flap(cycle, lift);
        if (!mob.isInvisible()) {
            boolean explode = mob.boss && mob.deathTime > 0;
            if (explode) draw(mob, partial, cycle, pose, buffers.getBuffer(dying), light, OverlayTexture.NO_OVERLAY, mob.deathTime / 200F);
            draw(mob, partial, cycle, pose, buffers.getBuffer(explode ? decal : normal), light, OverlayTexture.pack(0, mob.hurtTime > 0), 1);
            draw(mob, partial, cycle, pose, buffers.getBuffer(eyes), 15728640, OverlayTexture.NO_OVERLAY, 1);
        }
        pose.popPose();
        Entity other = mob.beamEnd();
        if (mob.boss && other instanceof AbyssDragon.Spectral) {
            float bob = Mth.sin(partial * .2F) * .5F + .5F;
            bob = (bob * bob + bob) * .2F;
            var difference = other.position().subtract(mob.getPosition(partial));
            EnderDragonRenderer.renderCrystalBeams((float)difference.x, (float)difference.y - 1 + bob, (float)difference.z,
                    partial, mob.tickCount, pose, buffers, light);
        }
        super.render(mob, yaw, partial, pose, buffers, light);
    }
    private static float turn(double value) { return (float)Mth.wrapDegrees(value); }
    private void draw(AbyssDragon mob, float partial, float cycle, PoseStack pose, VertexConsumer out, int light, int overlay, float alpha) {
        float bend = turn(mob.yawAt(5, partial) - mob.yawAt(10, partial));
        float middle = turn(mob.yawAt(5, partial) + bend / 2);
        int tint = FastColor.ARGB32.color(Mth.clamp(Math.round(alpha * 255F), 0, 255), 255, 255, 255);
        for (int end = 0; end < 2; end++) {
            boolean tail = end == 1;
            int pivot = tail ? 11 : 6;
            double baseYaw = mob.yawAt(pivot, partial), baseY = mob.heightAt(pivot, partial);
            float x = 0, y = tail ? 10 : 20, z = tail ? 60 : -12, wave = 0;
            for (int i = 0; i < (tail ? 12 : 5); i++) {
                int frame = tail ? 12 + i : 5 - i;
                double direction = mob.yawAt(frame, partial);
                float phase = i * .45F + cycle;
                wave = tail ? wave + Mth.sin(phase) * .05F : Mth.cos(phase) * .15F;
                neck.setPos(x, y, z);
                neck.yRot = (turn(direction - baseYaw) * 1.5F + (tail ? 180 : 0)) * Mth.DEG_TO_RAD;
                neck.xRot = wave + (float)(mob.heightAt(frame, partial) - baseY) * Mth.DEG_TO_RAD * 7.5F;
                neck.zRot = turn(direction - middle) * Mth.DEG_TO_RAD * (tail ? 1.5F : -1.5F);
                neck.render(pose, out, light, overlay, tint);
                float horizontal = Mth.cos(neck.xRot) * 10;
                x -= Mth.sin(neck.yRot) * horizontal;
                y += Mth.sin(neck.xRot) * 10;
                z -= Mth.cos(neck.yRot) * horizontal;
            }
            if (tail) break;
            head.setPos(x, y, z);
            head.yRot = turn(mob.yawAt(0, partial) - baseYaw) * Mth.DEG_TO_RAD;
            head.zRot = -turn(mob.yawAt(0, partial) - middle) * Mth.DEG_TO_RAD;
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
