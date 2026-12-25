package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.Equippable;

final class GhoulRenderer extends MobRenderer<ArmedUndead, GhoulRenderer.State, GhoulRenderer.Model> {
    private static final Identifier SKIN = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/omothol_ghoul.png");
    private static final List<Identifier> SKINS = Catalog.GHOUL_VARIANTS.stream().map(name ->
            Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/" + name + ".png")).toList();

    static final class State extends ArmedEntityRenderState {
        Identifier skin = SKIN;
        boolean omothol;
        boolean riding;
        boolean crouching;
        final Map<EquipmentSlot, ItemStack> armor = new EnumMap<>(EquipmentSlot.class);
    }

    static final class HeadState extends BlockEntityRenderState {
        int variant = -1;
        int rotation;
    }

    static final class Head implements BlockEntityRenderer<GhoulHead.Tile, HeadState> {
        private final ModelPart root = RemnantRenderer.bake("ModelDGhead");
        Head(BlockEntityRendererProvider.Context context) {
            // 原摆件以零俯仰渲染下颚和牙齿，头骨保留构造时的倾角。
            for (String id : MobShape.get("ModelDGhead").parts().keySet()) {
                var part = root.getChild(id);
                part.yRot = 0;
                if (!id.equals("Head")) part.xRot = 0;
            }
        }
        @Override public HeadState createRenderState() { return new HeadState(); }
        @Override public void extractRenderState(GhoulHead.Tile tile, HeadState state, float tick, net.minecraft.world.phys.Vec3 camera,
                net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay overlay) {
            BlockEntityRenderer.super.extractRenderState(tile, state, tick, camera, overlay);
            var blockState = tile.getBlockState();
            if (blockState.getBlock() instanceof GhoulHead head) {
                state.variant = head.variant;
                state.rotation = blockState.getValue(GhoulHead.FACING).get2DDataValue() * 90;
            } else state.variant = -1;
        }
        @Override public void submit(HeadState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            if (state.variant < 0) return;
            pose.pushPose();
            pose.translate(0.5, 1.5, 0.5);
            pose.mulPose(Axis.ZP.rotationDegrees(180));
            pose.mulPose(Axis.YP.rotationDegrees(state.rotation));
            collector.submitModelPart(root, pose, RenderTypes.entityCutout(SKINS.get(state.variant)),
                    state.lightCoords, OverlayTexture.NO_OVERLAY, null);
            pose.popPose();
        }
    }

    GhoulRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(), 0.8F);
        addLayer(new ItemInHandLayer<>(this));
        addLayer(new Armor(this));
        addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getPlayerSkinRenderCache()));
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(ArmedUndead entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        ArmedEntityRenderState.extractArmedEntityRenderState(entity, state, this.itemModelResolver, partialTicks);
        state.skin = entity instanceof AntiUndead.Ghoul ? AntiRenderers.GHOUL
                : entity instanceof DepthsGhoul ghoul ? SKINS.get(ghoul.variant()) : SKIN;
        state.omothol = entity instanceof OmotholGhoul;
        state.riding = entity.isPassenger();
        state.crouching = entity.isCrouching();
        state.armor.clear();
        for (EquipmentSlot slot : Armor.ORDER) {
            var stack = entity.getItemBySlot(slot);
            Equippable eq = stack.get(DataComponents.EQUIPPABLE);
            if (eq != null && eq.slot() == slot) state.armor.put(slot, stack.copy());
        }
    }

    @Override public Identifier getTextureLocation(State state) { return state.skin; }

    @Override protected void scale(State state, PoseStack stack) {
        if (state.omothol) stack.scale(1.2F, 1.2F, 1.2F);
    }

    private static void childScale(PoseStack pose, boolean head) {
        float scale = head ? 0.75F : 0.5F;
        pose.scale(scale, scale, scale);
        pose.translate(0, (head ? 21 : 24) / 16F, 0);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.isBaby) {
            super.submit(state, pose, collector, camera);
            return;
        }
        // 幼体食尸鬼头部与身体采用不同缩放比，保留原版头大身小的比例。
        pose.pushPose();
        this.setupRotations(state, pose, state.bodyRot, state.scale);
        pose.scale(-1.0F, -1.0F, 1.0F);
        this.scale(state, pose);
        pose.translate(0.0F, -1.501F, 0.0F);
        this.model.setupAnim(state);
        boolean visible = this.isBodyVisible(state);
        boolean forceTransparent = !visible && !state.isInvisibleToPlayer;
        RenderType type = this.getRenderType(state, visible, forceTransparent, state.appearsGlowing());
        if (type != null) {
            int overlay = getOverlayCoords(state, this.getWhiteOverlayProgress(state));
            int tint = forceTransparent ? 654311423 : -1;
            pose.pushPose();
            childScale(pose, true);
            collector.submitModelPart(this.model.head, pose, type, state.lightCoords, overlay, null, false, false, tint, null, state.outlineColor);
            pose.popPose();
            pose.pushPose();
            childScale(pose, false);
            this.model.head.visible = false;
            collector.submitModelPart(this.model.root(), pose, type, state.lightCoords, overlay, null, false, false, tint, null, state.outlineColor);
            this.model.head.visible = true;
            pose.popPose();
        }
        if (this.shouldRenderLayers(state)) {
            for (var layer : this.layers) layer.submit(pose, collector, state.lightCoords, state, state.yRot, state.xRot);
        }
        pose.popPose();
        this.submitNameDisplay(state, pose, collector, camera);
    }

    static final class Model extends EntityModel<State> implements HeadedModel, ArmedModel<State> {
        private final ModelPart head = root.getChild("Head");
        private final ModelPart left = root.getChild("larm1"), right = root.getChild("rarm1");
        private final ModelPart leftLeg = root.getChild("lleg"), rightLeg = root.getChild("rleg");

        Model() { super(RemnantRenderer.bake("ModelDG")); }

        @Override public ModelPart getHead() { return head; }
        @Override public void translateToHand(State state, HumanoidArm hand, PoseStack stack) {
            if (state.isBaby) {
                // 抵消通用手持层的幼体变换，再使用原食尸鬼的偏移和倾角。
                stack.scale(2, 2, 2);
                stack.translate(0, -0.125F, 0);
                stack.mulPose(Axis.XP.rotationDegrees(20));
                stack.scale(0.5F, 0.5F, 0.5F);
            }
            (hand == HumanoidArm.LEFT ? left : right).translateAndRotate(stack);
            if (state.isBaby) stack.translate(-0.05F, 0.65F, 0);
            else stack.translate(-0.08F, 0.55F, -0.16F);
            stack.mulPose(Axis.XP.rotationDegrees(state.isBaby ? -70 : -45));
            if (state.crouching) stack.translate(0, 0.2F, 0);
        }

        @Override public void setupAnim(State mob) {
            super.setupAnim(mob);
            float stride = mob.walkAnimationPos, weight = mob.walkAnimationSpeed, age = mob.ageInTicks;
            head.xRot = mob.xRot * Mth.DEG_TO_RAD;
            head.yRot = mob.yRot * Mth.DEG_TO_RAD;
            rightLeg.xRot = mob.riding ? -1.2566371F : Mth.cos(stride * 0.6662F) * 1.4F * weight;
            leftLeg.xRot = mob.riding ? -1.2566371F : Mth.cos(stride * 0.6662F + Mth.PI) * 1.4F * weight;
            rightLeg.yRot = mob.riding ? 0.31415927F : 0;
            leftLeg.yRot = -rightLeg.yRot;
            float swing = Mth.sin(mob.attackTime * Mth.PI);
            float recovery = Mth.sin((1 - (1 - mob.attackTime) * (1 - mob.attackTime)) * Mth.PI);
            left.yRot = 0.1F - swing * 0.6F;
            right.yRot = -left.yRot;
            float raise = -0.84907913F - (swing * 1.2F - recovery * 0.4F);
            float idle = Mth.sin(age * 0.067F) * 0.05F;
            right.xRot = raise + idle;
            left.xRot = raise - idle;
            right.zRot = Mth.cos(age * 0.09F) * 0.05F + 0.05F;
            left.zRot = -right.zRot;
        }
    }

    private static final class Armor extends RenderLayer<State, Model> {
        private static final Map<EquipmentSlot, List<String>> PARTS = Map.of(
                EquipmentSlot.HEAD, List.of("Head"),
                EquipmentSlot.CHEST, List.of("chestplate", "Spine3", "rarm1", "larm1"),
                EquipmentSlot.LEGS, List.of("chestplate", "pelvis", "rleg", "lleg"),
                EquipmentSlot.FEET, List.of("rleg", "lleg"));
        private static final List<EquipmentSlot> ORDER = List.of(EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET, EquipmentSlot.HEAD);
        private static final Map<String, Identifier> TEXTURES = new HashMap<>();
        private final ModelPart leggings = RemnantRenderer.bake("ModelDGArmor", new CubeDeformation(0.5F));
        private final ModelPart outer = RemnantRenderer.bake("ModelDGArmor", new CubeDeformation(1));

        Armor(GhoulRenderer parent) { super(parent); }

        private static String material(ItemStack stack) {
            Equippable eq = stack.get(DataComponents.EQUIPPABLE);
            if (eq != null && eq.assetId().isPresent()) {
                var id = eq.assetId().get().identifier();
                if (Catalog.NS.equals(id.getNamespace())) return id.getPath();
                return switch (id.getPath()) {
                    case "chainmail", "diamond", "gold", "iron", "leather" -> id.getPath();
                    default -> id.getPath();
                };
            }
            return "missing";
        }

        private static RenderType layer(String name) {
            return RenderTypes.armorCutoutNoCull(TEXTURES.computeIfAbsent(name, key ->
                    Identifier.fromNamespaceAndPath(Catalog.NS, "textures/armor/ghoul/" + key + ".png")));
        }

        @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yaw, float pitch) {
            for (var slot : ORDER) {
                var stack = state.armor.get(slot);
                if (stack == null || stack.isEmpty()) continue;
                boolean inner = slot == EquipmentSlot.LEGS;
                var armor = inner ? leggings : outer;
                String texture = material(stack) + (inner ? "_2" : "_1");
                var custom = CompatMessages.armor.get(stack.getItem());
                var selected = custom == null ? layer(texture) : RenderTypes.armorCutoutNoCull(custom);
                boolean dyed = custom == null && (stack.has(net.minecraft.core.component.DataComponents.DYED_COLOR) || texture.startsWith("leather_"));
                int color = dyed ? ARGB.opaque(DyedItemColor.getOrDefault(stack, DyedItemColor.LEATHER_COLOR)) : -1;
                pose.pushPose();
                if (state.isBaby) childScale(pose, slot == EquipmentSlot.HEAD);
                for (String name : PARTS.get(slot)) {
                    var part = armor.getChild(name);
                    // 胸甲为护甲独有部件，头部和前臂子节点跟随各自的父部件。
                    if (!name.equals("chestplate")) part.loadPose(getParentModel().root().getChild(name).storePose());
                    collector.submitModelPart(part, pose, selected, light, OverlayTexture.NO_OVERLAY, null, false, stack.hasFoil(), color, null, state.outlineColor);
                    if (dyed) collector.submitModelPart(part, pose, layer(texture.startsWith("leather_") ?
                            texture + "_overlay" : texture), light, OverlayTexture.NO_OVERLAY, null, false, false, -1, null, state.outlineColor);
                }
                pose.popPose();
            }
        }
    }
}
