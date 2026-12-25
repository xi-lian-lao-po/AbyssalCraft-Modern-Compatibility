package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

final class JzaharRenderer extends MobRenderer<Jzahar, JzaharRenderer.State, JzaharRenderer.Body> {
    private static final Identifier SKIN = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/boss/jzahar.png");
    private static final Identifier HOLE = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/black_hole.png");

    static final class State extends LivingEntityRenderState {
        float attackTime;
    }

    JzaharRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Body(), 1);
        addLayer(new RenderLayer<>(this) {
            @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yaw, float pitch) {
                if (state.deathTime > 400) rays(pose, collector, state.deathTime, true);
            }
        });
    }
    @Override public State createRenderState() { return new State(); }
    @Override public void extractRenderState(Jzahar boss, State state, float partialTicks) {
        super.extractRenderState(boss, state, partialTicks);
        state.attackTime = boss.getAttackAnim(partialTicks);
    }
    @Override public Identifier getTextureLocation(State state) { return SKIN; }
    @Override protected void scale(State state, PoseStack stack) { stack.scale(1.5F, 1.5F, 1.5F); }
    @Override protected float getFlipDegrees() { return 0; }

    static final class Body extends EntityModel<State> {
        private final Map<String, ModelPart> parts = new HashMap<>();
        private final List<ModelPart> hidden = new ArrayList<>();
        Body() {
            super(RemnantRenderer.bake("ModelJzahar"));
            for (var id : MobShape.get("ModelJzahar").parts().keySet()) {
                var part = RemnantRenderer.find(root, id);
                parts.put(id, part);
                if (id.startsWith("foot") || id.startsWith("eye") || id.startsWith("facetentacle")
                        || id.startsWith("tentacle") || id.equals("abyssalnomicon") || id.equals("arm")) hidden.add(part);
            }
        }
        @Override public void setupAnim(State boss) {
            super.setupAnim(boss);
            boolean dying = boss.deathTime > 0;
            for (var part : hidden) part.visible = !dying;
            var head = parts.get("head");
            head.yRot = boss.yRot * Mth.DEG_TO_RAD;
            head.xRot = dying ? 20 : boss.xRot * Mth.DEG_TO_RAD;
            float hover = Mth.cos((boss.ageInTicks + 6) * .25F);
            head.y = dying ? -9.5F + hover : -28;
            for (int i = 1; i <= 5; i++) parts.get("body" + i).y = head.y;
            if (dying) return;
            parts.get("abyssalnomicon").y = -5.5F + hover;
            for (int i = 1; i <= 5; i++) parts.get("foot" + i).yRot =
                    Mth.cos(boss.walkAnimationPos * .6662F + (i % 2 == 0 ? Mth.PI : 0))
                            * boss.walkAnimationSpeed * (i == 2 || i == 3 ? 1.4F : 1);
            var arm = parts.get("arm");
            float swing = 1 - boss.attackTime;
            swing = 1 - swing * swing * swing * swing;
            arm.xRot = 1.2F * Mth.sin(swing * Mth.PI) + .75F * Mth.sin(boss.attackTime * Mth.PI);
            arm.yRot = -.2617994F + .2F * Mth.sin(Mth.sqrt(boss.attackTime) * Mth.TWO_PI)
                    + .4F * Mth.sin(Mth.sqrt(swing) * Mth.TWO_PI);
            arm.zRot = -.5235988F;
        }
    }

    static final class ForceState extends EntityRenderState {
        boolean implosion;
    }

    static final class Force<T extends GatekeeperForce> extends EntityRenderer<T, ForceState> {
        private int frames;
        Force(EntityRendererProvider.Context ctx) { super(ctx); }
        @Override public ForceState createRenderState() { return new ForceState(); }
        @Override public void extractRenderState(T e, ForceState state, float partialTicks) {
            super.extractRenderState(e, state, partialTicks);
            state.implosion = e instanceof GatekeeperForce.Implosion;
        }
        @Override public void submit(ForceState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            if (state.implosion) {
                if (state.ageInTicks > 0) rays(pose, collector, state.ageInTicks, false);
                return;
            }
            pose.pushPose();
            float wobble = Mth.sin(++frames / 10F) * .05F;
            pose.translate(.5, .5, .5);
            pose.scale(1 + wobble, 1 - wobble, 1);
            pose.mulPose(camera.orientation);
            pose.mulPose(Axis.ZP.rotationDegrees(frames * 2));
            collector.submitCustomGeometry(pose, RenderTypes.entityCutout(HOLE), (entry, out) -> {
                for (int i = 0; i < 4; i++) {
                    int u = i / 2, v = i == 1 || i == 2 ? 1 : 0;
                    out.addVertex(entry.pose(), 4 * u - 2, 4 * v - 2, 0).setColor(255, 255, 255, 255).setUv(u, v)
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(state.lightCoords).setNormal(entry, 0, 0, 1);
                }
            });
            pose.popPose();
        }
    }

    private static void rays(PoseStack pose, SubmitNodeCollector collector, float age, boolean death) {
        float progress = age / (death ? 400F : 380F);
        float fade = Math.max(0, (progress - (death ? .8F : 1)) / .2F);
        float scale = death ? .25F : 2 + progress;
        pose.pushPose();
        pose.scale(scale, scale, scale);
        if (!death) {
            pose.translate(0, .375, 0);
            pose.mulPose(new Quaternionf().rotationAxis(age * 2 * Mth.DEG_TO_RAD, 1, 1, 1));
        }
        collector.submitCustomGeometry(pose, RenderTypes.dragonRays(), (entry, out) -> {
            var random = new Random(432);
            var local = new PoseStack();
            local.last().pose().set(entry.pose());
            float span = death ? 360 : 720;
            for (int i = 0; i < (progress + progress * progress) * (death ? 15 : 80); i++) {
                for (int pass = 0; pass < 2; pass++) {
                    local.mulPose(Axis.XP.rotationDegrees(random.nextFloat() * span));
                    local.mulPose(Axis.YP.rotationDegrees(random.nextFloat() * span));
                    local.mulPose(Axis.ZP.rotationDegrees(random.nextFloat() * span + pass * progress * 90));
                }
                float y = random.nextFloat() * (death ? 20 : 40) + 5 + fade * (death ? 1 : 10);
                float w = random.nextFloat() * 2 + 1 + fade * (death ? 1 : 2);
                float x = (death ? .866F : 1) * w, z = (death ? -.5F : -1) * w;
                var matrix = local.last().pose();
                int alpha = (int)(255 * (1 - fade)) & 255;
                for (int side = 0; side < 3; side++) {
                    out.addVertex(matrix, 0, 0, 0).setColor(255, 255, 255, alpha);
                    for (int v = 0; v < 2; v++) {
                        int corner = (side + v) % 3;
                        out.addVertex(matrix, corner == 2 ? 0 : corner == 0 ? -x : x, y, corner == 2 ? w : z)
                                .setColor(death ? 81 : 255, death ? 189 : 255, death ? 178 : 255, 0);
                    }
                    out.addVertex(matrix, 0, 0, 0).setColor(255, 255, 255, alpha);
                }
            }
        });
        pose.popPose();
    }
}
