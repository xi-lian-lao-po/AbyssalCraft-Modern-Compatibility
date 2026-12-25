package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.blockentity.*;
import java.util.*;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.DyedItemColor;

final class GhoulRenderer extends MobRenderer<ArmedUndead, GhoulRenderer.Model> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/omothol_ghoul.png");

    private static final List<ResourceLocation> SKINS = Catalog.GHOUL_VARIANTS.stream().map(name ->
            ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/" + name + ".png")).toList();

    static final class Head implements BlockEntityRenderer<GhoulHead.Tile> {
        private final ModelPart root = RemnantRenderer.bake("ModelDGhead");
        Head(BlockEntityRendererProvider.Context context) {
            // 原摆件以零俯仰渲染下颚和牙齿，头骨保留构造时的倾角。
            for (String id : MobShape.get("ModelDGhead").parts().keySet()) {
                var part = root.getChild(id);
                part.yRot = 0;
                if (!id.equals("Head")) part.xRot = 0;
            }
        }
        @Override public void render(GhoulHead.Tile tile, float partial, PoseStack pose, MultiBufferSource buffers,
                int light, int overlay) {
            var state = tile.getBlockState();
            if (!(state.getBlock() instanceof GhoulHead head)) return;
            pose.pushPose();
            pose.translate(0.5, 1.5, 0.5);
            pose.mulPose(Axis.ZP.rotationDegrees(180));
            pose.mulPose(Axis.YP.rotationDegrees(state.getValue(GhoulHead.FACING).get2DDataValue() * 90));
            root.render(pose, buffers.getBuffer(RenderType.entityCutout(SKINS.get(head.variant))), light, overlay);
            pose.popPose();
        }
    }

    GhoulRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(), 0.8F);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
        addLayer(new Armor(this));
        addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getItemInHandRenderer()));
    }

    @Override public ResourceLocation getTextureLocation(ArmedUndead entity) {
        if (entity instanceof AntiUndead.Ghoul) return AntiRenderers.GHOUL;
        return entity instanceof DepthsGhoul ghoul ? SKINS.get(ghoul.variant()) : SKIN;
    }
    @Override protected void scale(ArmedUndead entity, PoseStack stack, float tick) {
        if (entity instanceof OmotholGhoul) stack.scale(1.2F, 1.2F, 1.2F);
    }

    private static void childScale(PoseStack pose, boolean head) {
        float scale = head ? 0.75F : 0.5F;
        pose.scale(scale, scale, scale);
        pose.translate(0, (head ? 21 : 24) / 16F, 0);
    }

    static final class Model extends HierarchicalModel<ArmedUndead> implements HeadedModel, ArmedModel {
        private final ModelPart root = RemnantRenderer.bake("ModelDG");
        private final ModelPart head = root.getChild("Head"), left = root.getChild("larm1"), right = root.getChild("rarm1");
        private final ModelPart leftLeg = root.getChild("lleg"), rightLeg = root.getChild("rleg");
        private boolean crouching;

        @Override public ModelPart root() { return root; }
        @Override public ModelPart getHead() { return head; }
        @Override public void translateToHand(HumanoidArm hand, PoseStack stack) {
            if (young) {
                // 抵消通用手持层的幼体变换，再使用原食尸鬼的偏移和倾角。
                stack.scale(2, 2, 2);
                stack.translate(0, -0.125F, 0);
                stack.mulPose(Axis.XP.rotationDegrees(20));
                stack.scale(0.5F, 0.5F, 0.5F);
            }
            (hand == HumanoidArm.LEFT ? left : right).translateAndRotate(stack);
            if (young) stack.translate(-0.05F, 0.65F, 0);
            else stack.translate(-0.08F, 0.55F, -0.16F);
            stack.mulPose(Axis.XP.rotationDegrees(young ? -70 : -45));
            if (crouching) stack.translate(0, 0.2F, 0);
        }

        @Override public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
            if (!young) {
                root.render(pose, buffer, light, overlay, color);
                return;
            }
            pose.pushPose();
            childScale(pose, true);
            head.render(pose, buffer, light, overlay, color);
            pose.popPose();
            pose.pushPose();
            childScale(pose, false);
            head.visible = false;
            root.render(pose, buffer, light, overlay, color);
            head.visible = true;
            pose.popPose();
        }

        @Override public void setupAnim(ArmedUndead mob, float stride, float weight, float age, float yaw, float pitch) {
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

    private static final class Armor extends RenderLayer<ArmedUndead, Model> {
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
            var key = type.unwrapKey();
            if (key.isPresent() && Catalog.NS.equals(key.get().location().getNamespace()))
                return key.get().location().getPath();
            if (type.is(ArmorMaterials.CHAIN)) return "chainmail";
            if (type.is(ArmorMaterials.DIAMOND)) return "diamond";
            if (type.is(ArmorMaterials.GOLD)) return "gold";
            if (type.is(ArmorMaterials.IRON)) return "iron";
            if (type.is(ArmorMaterials.LEATHER)) return "leather";
            return "missing";
        }

        private static RenderType layer(String name) {
            return RenderType.armorCutoutNoCull(TEXTURES.computeIfAbsent(name, key ->
                    ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/armor/ghoul/" + key + ".png")));
        }

        @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, ArmedUndead entity, float stride,
                float weight, float partial, float age, float yaw, float pitch) {
            for (var slot : ORDER) {
                var stack = entity.getItemBySlot(slot);
                if (!(stack.getItem() instanceof ArmorItem item) || item.getEquipmentSlot() != slot) continue;
                boolean inner = slot == EquipmentSlot.LEGS;
                var armor = inner ? leggings : outer;
                String texture = material(item) + (inner ? "_2" : "_1");
                var custom = CompatMessages.armor.get(item);
                var selected = custom == null ? layer(texture) : RenderType.armorCutoutNoCull(custom);
                boolean dyed = custom == null && stack.is(ItemTags.DYEABLE);
                int color = dyed ? FastColor.ARGB32.opaque(DyedItemColor.getOrDefault(stack, DyedItemColor.LEATHER_COLOR)) : -1;
                pose.pushPose();
                if (entity.isBaby()) childScale(pose, slot == EquipmentSlot.HEAD);
                for (String name : PARTS.get(slot)) {
                    var part = armor.getChild(name);
                    // 胸甲为护甲独有部件，头部和前臂子节点跟随各自的父部件。
                    if (!name.equals("chestplate")) part.copyFrom(getParentModel().root.getChild(name));
                    part.render(pose, buffers.getBuffer(selected), light, OverlayTexture.NO_OVERLAY, color);
                    if (dyed) part.render(pose, buffers.getBuffer(layer(texture.startsWith("leather_") ?
                            texture + "_overlay" : texture)), light, OverlayTexture.NO_OVERLAY);
                    if (stack.hasFoil()) part.render(pose, buffers.getBuffer(RenderType.armorEntityGlint()),
                            light, OverlayTexture.NO_OVERLAY);
                }
                pose.popPose();
            }
        }
    }
}
