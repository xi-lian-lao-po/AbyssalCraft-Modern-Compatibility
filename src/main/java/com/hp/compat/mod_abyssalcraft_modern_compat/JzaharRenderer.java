package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

final class JzaharRenderer extends MobRenderer<Jzahar, JzaharRenderer.Body> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/boss/jzahar.png");
    private static final ResourceLocation HOLE = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/black_hole.png");
    JzaharRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Body(), 1);
        addLayer(new RenderLayer<Jzahar, Body>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, Jzahar boss, float step, float amount,
                    float partial, float age, float yaw, float pitch) {
                if (boss.deathTime > 400) rays(pose, buffers, boss.deathTime + partial, true);
            }
        });
    }
    @Override public ResourceLocation getTextureLocation(Jzahar boss) { return SKIN; }
    @Override protected void scale(Jzahar boss, PoseStack stack, float partial) { stack.scale(1.5F, 1.5F, 1.5F); }
    @Override protected float getFlipDegrees(Jzahar boss) { return 0; }

    static final class Body extends HierarchicalModel<Jzahar> {
        private final ModelPart root = RemnantRenderer.bake("ModelJzahar");
        private final Map<String, ModelPart> parts = new HashMap<>();
        private final List<ModelPart> hidden = new ArrayList<>();
        Body() {
            for (var id : MobShape.get("ModelJzahar").parts().keySet()) {
                var part = getAnyDescendantWithName(id).orElseThrow();
                parts.put(id, part);
                if (id.startsWith("foot") || id.startsWith("eye") || id.startsWith("facetentacle")
                        || id.startsWith("tentacle") || id.equals("abyssalnomicon") || id.equals("arm")) hidden.add(part);
            }
        }
        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(Jzahar boss, float stride, float amount, float age, float yaw, float pitch) {
            boolean dying = boss.deathTime > 0;
            for (var part : hidden) part.visible = !dying;
            var head = parts.get("head");
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = dying ? 20 : pitch * Mth.DEG_TO_RAD;
            float hover = Mth.cos((age + 6) * .25F);
            head.y = dying ? -9.5F + hover : -28;
            for (int i = 1; i <= 5; i++) parts.get("body" + i).y = head.y;
            if (dying) return;
            parts.get("abyssalnomicon").y = -5.5F + hover;
            for (int i = 1; i <= 5; i++) parts.get("foot" + i).yRot = Mth.cos(stride * .6662F + (i % 2 == 0 ? Mth.PI : 0))
                    * amount * (i == 2 || i == 3 ? 1.4F : 1);
            var arm = parts.get("arm");
            float swing = 1 - attackTime;
            swing = 1 - swing * swing * swing * swing;
            arm.xRot = 1.2F * Mth.sin(swing * Mth.PI) + .75F * Mth.sin(attackTime * Mth.PI);
            arm.yRot = -.2617994F + .2F * Mth.sin(Mth.sqrt(attackTime) * Mth.TWO_PI)
                    + .4F * Mth.sin(Mth.sqrt(swing) * Mth.TWO_PI);
            arm.zRot = -.5235988F;
        }
    }
    static final class Force<T extends GatekeeperForce> extends EntityRenderer<T> {
        private int frames;
        Force(EntityRendererProvider.Context ctx) { super(ctx); }
        @Override public ResourceLocation getTextureLocation(T e) { return HOLE; }
        @Override public void render(T e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            if (e instanceof GatekeeperForce.Implosion) {
                if (e.tickCount > 0) rays(pose, buffers, e.tickCount + partial, false);
                return;
            }
            pose.pushPose();
            float wobble = Mth.sin(++frames / 10F) * .05F;
            pose.translate(.5, .5, .5);
            pose.scale(1 + wobble, 1 - wobble, 1);
            pose.mulPose(entityRenderDispatcher.cameraOrientation());
            pose.mulPose(Axis.ZP.rotationDegrees(frames * 2));
            var out = buffers.getBuffer(RenderType.entityCutoutNoCull(HOLE));
            for (int i = 0; i < 4; i++) {
                int u = i / 2, v = i == 1 || i == 2 ? 1 : 0;
                out.vertex(pose.last().pose(), 4 * u - 2, 4 * v - 2, 0).color(255,255,255,255).uv(u,v)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.last().normal(),0,0,1).endVertex();
            }
            pose.popPose();
        }
    }
    private static void rays(PoseStack pose, MultiBufferSource buffers, float age, boolean death) {
        float progress = age / (death ? 400F : 380F);
        float fade = Math.max(0, (progress - (death ? .8F : 1)) / .2F);
        float scale = death ? .25F : 2 + progress;
        var random = new Random(432);
        pose.pushPose();
        pose.scale(scale, scale, scale);
        if (!death) {
            pose.translate(0, .375, 0);
            pose.mulPose(new Quaternionf().rotationAxis(age * 2 * Mth.DEG_TO_RAD, 1, 1, 1));
        }
        var out = buffers.getBuffer(RenderType.lightning());
        float span = death ? 360 : 720;
        for (int i = 0; i < (progress + progress * progress) * (death ? 15 : 80); i++) {
            for (int pass = 0; pass < 2; pass++) {
                pose.mulPose(Axis.XP.rotationDegrees(random.nextFloat() * span));
                pose.mulPose(Axis.YP.rotationDegrees(random.nextFloat() * span));
                pose.mulPose(Axis.ZP.rotationDegrees(random.nextFloat() * span + pass * progress * 90));
            }
            float y = random.nextFloat() * (death ? 20 : 40) + 5 + fade * (death ? 1 : 10);
            float w = random.nextFloat() * 2 + 1 + fade * (death ? 1 : 2);
            float x = (death ? .866F : 1) * w, z = (death ? -.5F : -1) * w;
            for (int side = 0; side < 3; side++) {
                var matrix = pose.last().pose();
                int alpha = (int)(255 * (1 - fade)) & 255;
                out.vertex(matrix,0,0,0).color(255,255,255,alpha).endVertex();
                for (int v = 0; v < 2; v++) {
                    int corner = (side + v) % 3;
                    out.vertex(matrix, corner == 2 ? 0 : corner == 0 ? -x : x, y, corner == 2 ? w : z)
                            .color(death ? 81 : 255, death ? 189 : 255, death ? 178 : 255, 0).endVertex();
                }
                out.vertex(matrix,0,0,0).color(255,255,255,alpha).endVertex();
            }
        }
        pose.popPose();
    }
}
