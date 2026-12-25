package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

final class DreadSpawnRenderer extends MobRenderer<DreadSpawn, DreadSpawnRenderer.State, EntityModel<LivingEntityRenderState>> {
    private final Identifier skin;
    private final int size;

    static final class State extends LivingEntityRenderState {
        int entityId;
    }

    DreadSpawnRenderer(EntityRendererProvider.Context context, int size) {
        super(context, size == 3 ? new DreadServantRenderer.Body(true) : castModel(new Body()), .5F);
        this.size = size;
        skin = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/" + switch (size) {
            case 1 -> "dread_spawn.png";
            case 2 -> "greater_dread_spawn.png";
            default -> "elite/lesser_dreadbeast.png";
        });
    }
    @SuppressWarnings("unchecked")
    private static EntityModel<LivingEntityRenderState> castModel(EntityModel<? extends LivingEntityRenderState> model) {
        return (EntityModel<LivingEntityRenderState>)model;
    }
    @Override public State createRenderState() { return new State(); }
    @Override public void extractRenderState(DreadSpawn mob, State state, float partialTicks) {
        super.extractRenderState(mob, state, partialTicks);
        state.entityId = mob.getId();
    }
    @Override public Identifier getTextureLocation(State state) { return skin; }
    @Override protected void scale(State state, PoseStack pose) { pose.scale(size, size, size); }

    private static final class Body extends EntityModel<State> {
        private final ModelPart arm = RemnantRenderer.find(root, "arm");
        private final ModelPart thing = RemnantRenderer.find(root, "thing");
        private final ModelPart head = RemnantRenderer.find(root, "head");
        private final ModelPart[] arms = {
                RemnantRenderer.find(root, "arm1"),
                RemnantRenderer.find(root, "arm2"),
                RemnantRenderer.find(root, "arm3")};
        private final ModelPart[][] tips = new ModelPart[3][4];
        Body() {
            super(RemnantRenderer.bake("ModelDreadSpawn"));
            for (int i = 0; i < 3; i++) for (int k = 0; k < 4; k++)
                tips[i][k] = RemnantRenderer.find(root, "t" + (i + 1) + (k == 0 ? "" : Integer.toString(k)));
        }
        @Override public void setupAnim(State mob) {
            super.setupAnim(mob);
            float step = mob.walkAnimationPos, weight = mob.walkAnimationSpeed, yaw = mob.yRot;
            arm.yRot = Mth.cos(step * .6662F + Mth.PI) * weight;
            float swing = Mth.sin(mob.ageInTicks * (.02F * (mob.entityId % 10))) * 4.5F * Mth.DEG_TO_RAD;
            for (var joint : arms) joint.yRot = swing;
            thing.zRot = Mth.cos(step * .6662F) * 1.4F * weight;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            for (int i = 0; i < 3; i++) {
                float angle = Mth.cos(mob.ageInTicks * (i == 0 ? .03F : i == 1 ? .04F : -.04F)) * 4.25F * Mth.DEG_TO_RAD;
                for (var tip : tips[i]) tip.zRot = angle;
            }
        }
    }
}
