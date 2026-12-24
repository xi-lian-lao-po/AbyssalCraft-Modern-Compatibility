package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;

final class GhoulRenderer extends MobRenderer<OmotholGhoul, GhoulRenderer.Model> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/omothol_ghoul.png");

    GhoulRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(), 0.8F);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
        addLayer(new Armor(this));
        addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getItemInHandRenderer()));
    }

    @Override public ResourceLocation getTextureLocation(OmotholGhoul entity) { return SKIN; }
    @Override protected void scale(OmotholGhoul entity, PoseStack stack, float tick) { stack.scale(1.2F, 1.2F, 1.2F); }

    static final class Model extends HierarchicalModel<OmotholGhoul> implements HeadedModel, ArmedModel {
        private final ModelPart root = RemnantRenderer.bake("ModelDG");
        private final ModelPart head = root.getChild("Head"), left = root.getChild("larm1"), right = root.getChild("rarm1");
        private final ModelPart leftLeg = root.getChild("lleg"), rightLeg = root.getChild("rleg");
        private boolean crouching;

        @Override public ModelPart root() { return root; }
        @Override public ModelPart getHead() { return head; }
        @Override public void translateToHand(HumanoidArm hand, PoseStack stack) {
            (hand == HumanoidArm.LEFT ? left : right).translateAndRotate(stack);
            stack.translate(-0.08F, 0.55F, -0.16F);
            stack.mulPose(Axis.XP.rotationDegrees(-45));
            if (crouching) stack.translate(0, 0.2F, 0);
        }

        @Override public void setupAnim(OmotholGhoul mob, float stride, float weight, float age, float yaw, float pitch) {
            crouching = mob.isCrouching();
            head.xRot = pitch * Mth.DEG_TO_RAD;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            rightLeg.xRot = riding ? -1.2566371F : Mth.cos(stride * 0.6662F) * 1.4F * weight;
            leftLeg.xRot = riding ? -1.2566371F : Mth.cos(stride * 0.6662F + Mth.PI) * 1.4F * weight;
            rightLeg.yRot = riding ? 0.31415927F : 0;
            leftLeg.yRot = -rightLeg.yRot;
            float swing = Mth.sin(attackTime * Mth.PI);
            float recovery = Mth.sin((1 - (1 - attackTime) * (1 - attackTime)) * Mth.PI);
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

    private static final class Armor extends RenderLayer<OmotholGhoul, Model> {
        private static final Map<EquipmentSlot, List<String>> PARTS = Map.of(
                EquipmentSlot.HEAD, List.of("Head"),
                EquipmentSlot.CHEST, List.of("chestplate", "Spine3", "rarm1", "larm1"),
                EquipmentSlot.LEGS, List.of("chestplate", "pelvis", "rleg", "lleg"),
                EquipmentSlot.FEET, List.of("rleg", "lleg"));
        private static final List<EquipmentSlot> ORDER = List.of(EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET, EquipmentSlot.HEAD);
        private static final Map<String, ResourceLocation> TEXTURES = new HashMap<>();
        private final ModelPart leggings = RemnantRenderer.bake("ModelDGArmor", new CubeDeformation(0.5F));
        private final ModelPart outer = RemnantRenderer.bake("ModelDGArmor", new CubeDeformation(1));

        Armor(GhoulRenderer parent) { super(parent); }

        private static String material(ArmorItem item) {
            var type = item.getMaterial();
            if (type instanceof Outfit local) return local.name().toLowerCase(Locale.ROOT);
            if (type instanceof ArmorMaterials vanilla) return switch (vanilla) {
                case CHAIN, DIAMOND, GOLD, IRON, LEATHER -> vanilla.getName();
                default -> "missing";
            };
            return "missing";
        }

        private static RenderType layer(String name) {
            return RenderType.armorCutoutNoCull(TEXTURES.computeIfAbsent(name, key ->
                    ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/armor/ghoul/" + key + ".png")));
        }

        @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, OmotholGhoul entity, float stride,
                float weight, float partial, float age, float yaw, float pitch) {
            for (var slot : ORDER) {
                var stack = entity.getItemBySlot(slot);
                if (!(stack.getItem() instanceof ArmorItem item) || item.getEquipmentSlot() != slot) continue;
                boolean inner = slot == EquipmentSlot.LEGS;
                var armor = inner ? leggings : outer;
                String texture = material(item) + (inner ? "_2" : "_1");
                boolean dyed = item instanceof DyeableLeatherItem;
                int color = item instanceof DyeableLeatherItem leather ? leather.getColor(stack) : 0xffffff;
                for (String name : PARTS.get(slot)) {
                    var part = armor.getChild(name);
                    // 胸甲为护甲独有部件，头部和前臂子节点跟随各自的父部件。
                    if (!name.equals("chestplate")) part.copyFrom(getParentModel().root.getChild(name));
                    part.render(pose, buffers.getBuffer(layer(texture)), light, OverlayTexture.NO_OVERLAY,
                            (color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, 1);
                    if (dyed) part.render(pose, buffers.getBuffer(layer(texture.startsWith("leather_") ?
                            texture + "_overlay" : texture)), light, OverlayTexture.NO_OVERLAY);
                    if (stack.hasFoil()) part.render(pose, buffers.getBuffer(RenderType.armorEntityGlint()),
                            light, OverlayTexture.NO_OVERLAY);
                }
            }
        }
    }
}
