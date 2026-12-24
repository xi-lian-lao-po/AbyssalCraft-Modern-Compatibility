package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class DreadSpawnRenderer extends MobRenderer<DreadSpawn, HierarchicalModel<DreadSpawn>> {
    private final ResourceLocation skin;
    private final int size;
    DreadSpawnRenderer(EntityRendererProvider.Context context, int size) {
        super(context, size == 3 ? new DreadServantRenderer.Body<DreadSpawn>(true) : new Body(), .5F);
        this.size = size;
        skin = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/" + switch (size) {
            case 1 -> "dread_spawn.png";
            case 2 -> "greater_dread_spawn.png";
            default -> "elite/lesser_dreadbeast.png";
        });
    }
    @Override public ResourceLocation getTextureLocation(DreadSpawn mob) { return skin; }
    @Override protected void scale(DreadSpawn mob, PoseStack pose, float partial) { pose.scale(size, size, size); }

    private static final class Body extends HierarchicalModel<DreadSpawn> {
        private final ModelPart root = RemnantRenderer.bake("ModelDreadSpawn");
        private final ModelPart arm = part("arm"), thing = part("thing"), head = part("head");
        private final ModelPart[] arms = {part("arm1"), part("arm2"), part("arm3")};
        private final ModelPart[][] tips = new ModelPart[3][4];
        Body() {
            for (int i = 0; i < 3; i++) for (int k = 0; k < 4; k++)
                tips[i][k] = part("t" + (i + 1) + (k == 0 ? "" : Integer.toString(k)));
        }
        private ModelPart part(String name) { return getAnyDescendantWithName(name).orElseThrow(); }
        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(DreadSpawn mob, float step, float weight, float age, float yaw, float pitch) {
            arm.yRot = Mth.cos(step * .6662F + Mth.PI) * weight;
            float swing = Mth.sin(mob.tickCount * (.02F * (mob.getId() % 10))) * 4.5F * Mth.DEG_TO_RAD;
            for (var joint : arms) joint.yRot = swing;
            thing.zRot = Mth.cos(step * .6662F) * 1.4F * weight;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            for (int i = 0; i < 3; i++) {
                float angle = Mth.cos(mob.tickCount * (i == 0 ? .03F : i == 1 ? .04F : -.04F)) * 4.25F * Mth.DEG_TO_RAD;
                for (var tip : tips[i]) tip.zRot = angle;
            }
        }
    }
}
