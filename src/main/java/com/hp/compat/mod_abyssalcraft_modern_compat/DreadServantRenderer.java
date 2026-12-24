package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class DreadServantRenderer<T extends DreadServant> extends MobRenderer<T, DreadServantRenderer.Body<T>> {
    private final ResourceLocation skin;
    DreadServantRenderer(EntityRendererProvider.Context context, boolean spawn) {
        super(context, new Body<>(spawn), .5F);
        skin = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/" +
                (spawn ? "spawn_of_chagaroth.png" : "chagarothfist.png"));
    }
    @Override public ResourceLocation getTextureLocation(T entity) { return skin; }

    static final class Body<T extends net.minecraft.world.entity.Mob> extends HierarchicalModel<T> {
        private final ModelPart root, eye;
        private final ModelPart[][] legs = new ModelPart[4][3];
        Body(boolean spawn) {
            root = RemnantRenderer.bake(spawn ? "ModelChagarothSpawn" : "ModelChagarothFist");
            eye = spawn ? null : root.getChild("eye");
            if (spawn) {
                String[] names = {"frontleg", "leftleg", "backleg", "rightleg"};
                for (int row = 0; row < 4; row++) for (int i = 0; i < 3; i++)
                    legs[row][i] = root.getChild(names[row] + (i + 1));
            }
        }
        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(T entity, float step, float weight, float age, float yaw, float pitch) {
            if (eye != null) {
                eye.yRot = eye.xRot = yaw * Mth.DEG_TO_RAD;
                return;
            }
            float a = Mth.cos(step * .6662F) * weight;
            float b = Mth.cos(step * .6662F + Mth.PI) * weight;
            for (int i = 0; i < 3; i++) {
                legs[0][i].yRot = b;
                legs[1][i].yRot = a;
                legs[2][i].yRot = a * 1.4F;
                legs[3][i].yRot = b * 1.4F;
            }
        }
    }
}
