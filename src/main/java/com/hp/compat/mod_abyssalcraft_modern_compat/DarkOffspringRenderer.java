package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class DarkOffspringRenderer extends MobRenderer<DarkOffspring, DarkOffspringRenderer.Body> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/shub_offspring.png");
    DarkOffspringRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Body(), 1);
        addLayer(new EyesLayer<>(this) {
            private final RenderType eyes = RenderType.eyes(ResourceLocation.fromNamespaceAndPath(Catalog.NS,
                    "textures/model/shub_offspring_eyes.png"));
            @Override public RenderType renderType() { return eyes; }
        });
    }
    @Override public ResourceLocation getTextureLocation(DarkOffspring mob) { return SKIN; }

    static final class Body extends HierarchicalModel<DarkOffspring> {
        private static final float[] BIAS = {.27925268F, 0, -.43633232F, -.715585F, .27925268F, -.27925268F};
        private final ModelPart root = RemnantRenderer.bake("ModelShubOffspring");
        private final ModelPart head = part("headJoint"), right = part("rLeg01a"), left = part("lLeg01a"), rear = part("lLeg02a");
        private final ModelPart[] leftSpikes = new ModelPart[6], rightSpikes = new ModelPart[6];
        Body() {
            for (int i = 0; i < 6; i++) {
                leftSpikes[i] = part("lspike0" + (i + 1) + "a");
                rightSpikes[i] = part("rspike0" + (i + 1) + "a");
            }
        }
        private ModelPart part(String key) { return getAnyDescendantWithName(key).orElseThrow(); }
        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(DarkOffspring mob, float walk, float weight, float age, float yaw, float pitch) {
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            float stride = Mth.cos(walk * .6662F + Mth.PI) * .7F * weight;
            right.zRot = Mth.cos(walk * .6662F) * .7F * weight + 1.0471976F;
            left.zRot = stride - 1.0471976F;
            rear.yRot = stride - .4886922F;
            float sway = Mth.sin((walk * .4F + 2) * 1.5F) * .3F * weight * .3F * .4F;
            float s = Mth.sin(mob.tickCount * .2F), c = Mth.cos(mob.tickCount * .2F);
            for (int i = 0; i < 6; i++) {
                float wave = switch (i % 3) { case 0 -> s * .3F; case 1 -> c * .4F; default -> c * .5F; };
                leftSpikes[i].yRot = wave * .1F + .1F + sway + BIAS[i];
                rightSpikes[i].yRot = wave * .05F - .1F + sway - BIAS[i];
            }
        }
    }
}
