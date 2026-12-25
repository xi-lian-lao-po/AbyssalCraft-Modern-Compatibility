package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

final class DarkOffspringRenderer extends MobRenderer<DarkOffspring, LivingEntityRenderState, DarkOffspringRenderer.Body> {
    private static final Identifier SKIN = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/shub_offspring.png");
    private static final Identifier EYE_TEX = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/shub_offspring_eyes.png");
    DarkOffspringRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Body(), 1);
        var eyes = ClientPalette.eyes(EYE_TEX);
        addLayer(new EyesLayer<>(this) {
            @Override public RenderType renderType() { return eyes; }
        });
    }
    @Override public LivingEntityRenderState createRenderState() { return new LivingEntityRenderState(); }
    @Override public Identifier getTextureLocation(LivingEntityRenderState state) { return SKIN; }

    static final class Body extends EntityModel<LivingEntityRenderState> {
        private static final float[] BIAS = {.27925268F, 0, -.43633232F, -.715585F, .27925268F, -.27925268F};
        private final ModelPart head = part("headJoint"), right = part("rLeg01a"), left = part("lLeg01a"), rear = part("lLeg02a");
        private final ModelPart[] leftSpikes = new ModelPart[6], rightSpikes = new ModelPart[6];
        Body() {
            super(RemnantRenderer.bake("ModelShubOffspring"));
            for (int i = 0; i < 6; i++) {
                leftSpikes[i] = part("lspike0" + (i + 1) + "a");
                rightSpikes[i] = part("rspike0" + (i + 1) + "a");
            }
        }
        private ModelPart part(String key) { return RemnantRenderer.find(root, key); }
        @Override public void setupAnim(LivingEntityRenderState mob) {
            super.setupAnim(mob);
            float walk = mob.walkAnimationPos, weight = mob.walkAnimationSpeed;
            head.yRot = mob.yRot * Mth.DEG_TO_RAD;
            head.xRot = mob.xRot * Mth.DEG_TO_RAD;
            float stride = Mth.cos(walk * .6662F + Mth.PI) * .7F * weight;
            right.zRot = Mth.cos(walk * .6662F) * .7F * weight + 1.0471976F;
            left.zRot = stride - 1.0471976F;
            rear.yRot = stride - .4886922F;
            float sway = Mth.sin((walk * .4F + 2) * 1.5F) * .3F * weight * .3F * .4F;
            float s = Mth.sin(mob.ageInTicks * .2F), c = Mth.cos(mob.ageInTicks * .2F);
            for (int i = 0; i < 6; i++) {
                float wave = switch (i % 3) { case 0 -> s * .3F; case 1 -> c * .4F; default -> c * .5F; };
                leftSpikes[i].yRot = wave * .1F + .1F + sway + BIAS[i];
                rightSpikes[i].yRot = wave * .05F - .1F + sway - BIAS[i];
            }
        }
    }
}
