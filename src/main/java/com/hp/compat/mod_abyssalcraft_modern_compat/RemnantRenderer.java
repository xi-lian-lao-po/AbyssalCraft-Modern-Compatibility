package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.List;
import java.util.Objects;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.Monster;

final class RemnantRenderer extends MobRenderer<Remnant, RemnantRenderer.State, RemnantRenderer.Model> {
    private static final List<Identifier> SKINS = RemnantData.NAMES.stream().map(name ->
            Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/remnant/" + name + ".png")).toList();

    static final class State extends LivingEntityRenderState {
        int profession;
        int entityId;
        float attackTime;
        boolean riding;
    }

    RemnantRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(false), 0.5F);
        addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getPlayerSkinRenderCache()));
    }

    @Override public State createRenderState() { return new State(); }
    @Override public void extractRenderState(Remnant entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.profession = entity.profession();
        state.entityId = entity.getId();
        state.attackTime = entity.getAttackAnim(partialTicks);
        state.riding = entity.isPassenger();
    }
    @Override public Identifier getTextureLocation(State state) { return SKINS.get(state.profession); }

    static ModelPart bake(String name) { return bake(name, CubeDeformation.NONE); }

    static ModelPart bake(String name, CubeDeformation size) {
        var data = MobShape.get(name);
        var mesh = new MeshDefinition();
        add(data, mesh.getRoot(), null, size);
        return LayerDefinition.create(mesh, data.width(), data.height()).bakeRoot();
    }

    // 替代旧 HierarchicalModel.getAnyDescendantWithName，在模型树中按名称查找子部件。
    static ModelPart find(ModelPart root, String name) {
        if (root.hasChild(name)) return root.getChild(name);
        for (var part : root.getAllParts()) {
            if (part.hasChild(name)) return part.getChild(name);
        }
        throw new IllegalArgumentException("Missing model part: " + name);
    }

    static void add(MobShape data, PartDefinition parent, String name, CubeDeformation size) {
        data.parts().forEach((id, shape) -> {
            if (!Objects.equals(name, shape.parent())) return;
            var b = shape.box();
            var p = shape.pivot();
            var r = shape.angles();
            var cube = CubeListBuilder.create().texOffs(shape.u(), shape.v()).mirror(shape.mirror()).addBox(b[0], b[1], b[2], b[3], b[4], b[5], size);
            var child = parent.addOrReplaceChild(id, cube, PartPose.offsetAndRotation(p[0], p[1], p[2], r[0], r[1], r[2]));
            add(data, child, id, size);
        });
    }

    static final class GuardRenderer extends MobRenderer<GatekeeperMinion, State, Model> {
        private static final Identifier SKIN = Identifier.fromNamespaceAndPath(Catalog.NS,
                "textures/model/elite/gatekeeperminion.png");
        GuardRenderer(EntityRendererProvider.Context context) {
            super(context, new Model(true), 0.5F);
            addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getPlayerSkinRenderCache()));
        }
        @Override public State createRenderState() { return new State(); }
        @Override public void extractRenderState(GatekeeperMinion entity, State state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            state.entityId = entity.getId();
            state.attackTime = entity.getAttackAnim(partialTicks);
            state.riding = entity.isPassenger();
        }
        @Override public Identifier getTextureLocation(State state) { return SKIN; }
    }

    static final class Model extends EntityModel<State> implements HeadedModel {
        private final boolean guard;
        private final ModelPart head, body, left, right;
        private final ModelPart[][] legs = new ModelPart[4][5];
        private final ModelPart[] tentacles = new ModelPart[4];

        Model(boolean guard) {
            super(bake(guard ? "ModelGatekeeperMinion" : "ModelRemnant"));
            this.guard = guard;
            head = root.getChild("head");
            body = root.getChild("body");
            left = root.getChild(guard ? "leftarm1" : "leftarm");
            right = root.getChild(guard ? "rightarm1" : "rightarm");
            for (int i = 0; i < 4; i++) {
                if (guard) {
                    legs[i][0] = root.getChild("rltentacle" + (i + 1));
                    legs[i][1] = root.getChild("lltentacle" + (i + 1));
                } else {
                    String name = "leg" + (i + 1);
                    legs[i][0] = root.getChild(name);
                    for (int n = 1; n < 5; n++) legs[i][n] = legs[i][n - 1].getChild(name + n);
                }
                tentacles[i] = (guard ? left.getChild("leftarm2") : left).getChild("tentacle" + (i + 1));
            }
        }

        @Override public ModelPart getHead() { return head; }

        @Override public void setupAnim(State mob) {
            super.setupAnim(mob);
            float stride = mob.walkAnimationPos, weight = mob.walkAnimationSpeed;
            float yaw = mob.yRot, pitch = mob.xRot, attackTime = mob.attackTime;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            float phase = stride * 0.6662F;
            float pulse = mob.ageInTicks * (0.03F * (mob.entityId % 10));
            float a = Mth.cos(phase), b = Mth.cos(phase + Mth.PI);
            for (int i = 0; i < 4; i++) {
                var limb = legs[i];
                boolean outer = i == 0 || i == 3;
                if (guard) {
                    float sway = (outer ? a : b) * 1.4F * weight;
                    limb[0].xRot = limb[1].xRot = limb[0].zRot = sway;
                    limb[1].zRot = -sway;
                    limb[0].yRot = limb[1].yRot = 0;
                } else {
                    float wave = i < 2 ? a : b;
                    limb[0].yRot = mob.riding ? (i % 2 == 0 ? 1 : -1) * Mth.PI / 10 : 0.6662F + wave * weight;
                    for (int n = 1; n < 5; n++) limb[n].yRot = wave * (2 - n * 0.1F) * weight * 0.5F;
                }
                var tip = tentacles[i];
                tip.xRot = (outer ? Mth.cos(pulse) : Mth.sin(pulse)) * 10.5F * Mth.DEG_TO_RAD;
                tip.zRot = (outer ? Mth.sin(pulse) : Mth.cos(pulse)) * 6.5F * Mth.DEG_TO_RAD;
                tip.yRot = 0;
            }
            float twist = Mth.sin(Mth.sqrt(attackTime) * Mth.TWO_PI) * 0.2F;
            float swing = Mth.sin(attackTime * Mth.PI);
            float t = 1 - attackTime;
            float reach = 1.2F * Mth.sin((1 - t * t * t * t) * Mth.PI) + swing * (0.7F - head.xRot) * 0.75F;
            if (!guard && mob.riding) reach += Mth.PI / 5;
            body.yRot = twist;
            left.xRot = a * weight - reach;
            right.xRot = b * weight - reach;
            left.yRot = -twist;
            right.yRot = 3 * twist;
            left.zRot = 0.4F * swing;
            right.zRot = -left.zRot;
        }
    }
}
