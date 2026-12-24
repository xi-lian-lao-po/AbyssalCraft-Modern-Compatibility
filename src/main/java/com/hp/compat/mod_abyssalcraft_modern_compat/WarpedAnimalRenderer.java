package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.DyeColor;

final class WarpedAnimalRenderer extends MobRenderer<WarpedAnimal, EntityModel<WarpedAnimal>> {
    private final ResourceLocation skin;

    WarpedAnimalRenderer(EntityRendererProvider.Context context, String id) {
        super(context, model(context, id), id.endsWith("sheep") ? .7F : .5F);
        boolean demon = id.startsWith("demon");
        String name = id.substring(demon ? 5 : 4);
        String path = switch (name) {
            case "pig" -> "pig/pig";
            case "cow" -> "cow/cow";
            case "sheep" -> "sheep/sheep";
            default -> "chicken";
        };
        skin = demon ? ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/demon_" + name + ".png")
                : ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/" + path + ".png");
        if (name.equals("sheep")) addLayer(new Wool(this, context, demon));
    }
    private static EntityModel<WarpedAnimal> model(EntityRendererProvider.Context context, String id) {
        if (id.endsWith("pig")) return new PigModel<>(context.bakeLayer(ModelLayers.PIG));
        if (id.endsWith("cow")) return new CowModel<>(context.bakeLayer(ModelLayers.COW));
        if (id.endsWith("chicken")) return new ChickenModel<>(context.bakeLayer(ModelLayers.CHICKEN));
        return new Fleece(context.bakeLayer(ModelLayers.SHEEP));
    }
    @Override protected float getBob(WarpedAnimal mob, float tick) {
        if (mob.species != WarpedAnimal.Species.CHICKEN) return super.getBob(mob, tick);
        return (Mth.sin(Mth.lerp(tick, mob.lastFlap, mob.flap)) + 1) * Mth.lerp(tick, mob.lastSpread, mob.spread);
    }
    @Override public ResourceLocation getTextureLocation(WarpedAnimal mob) { return skin; }

    private static final class Fleece extends QuadrupedModel<WarpedAnimal> {
        private float angle;
        Fleece(ModelPart root) { super(root, false, 8, 4, 2, 2, 24); }
        @Override public void prepareMobModel(WarpedAnimal mob, float step, float weight, float tick) {
            super.prepareMobModel(mob, step, weight, tick);
            int time = mob.grazing;
            float down = time <= 0 ? 0 : time < 4 ? (time - tick) / 4 : time <= 36 ? 1 : (40 - time + tick) / 4;
            head.y = 6 + down * 9;
            angle = time > 4 && time <= 36
                    ? Mth.PI / 5 + Mth.PI * .07F * Mth.sin((time - 4 - tick) / 32 * 28.7F)
                    : time > 0 ? Mth.PI / 5 : mob.getXRot() * Mth.DEG_TO_RAD;
        }
        @Override public void setupAnim(WarpedAnimal mob, float step, float weight, float age, float yaw, float pitch) {
            super.setupAnim(mob, step, weight, age, yaw, pitch);
            if (!mob.demon) head.xRot = angle;
        }
    }

    private static final class Wool extends RenderLayer<WarpedAnimal, EntityModel<WarpedAnimal>> {
        private final Fleece plain, player;
        private final ResourceLocation texture;
        private final Map<WarpedAnimal, VictimSkin> skins = new WeakHashMap<>();

        Wool(WarpedAnimalRenderer renderer, EntityRendererProvider.Context context, boolean demon) {
            super(renderer);
            plain = new Fleece(context.bakeLayer(ModelLayers.SHEEP_FUR));
            player = demon ? null : new Fleece(playerFleece());
            texture = demon ? ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/demon_sheep_fur.png")
                    : ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/sheep/sheep_fur.png");
        }

        private static ModelPart playerFleece() {
            var mesh = new MeshDefinition();
            var root = mesh.getRoot();
            root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(2, 2)
                    .addBox(-3, -4, -4, 6, 6, 6, new CubeDeformation(.6F)), PartPose.offset(0, 6, -8));
            root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(8, 10)
                    .addBox(-4, -10, -7, 8, 16, 6, new CubeDeformation(1.75F)), PartPose.offsetAndRotation(0, 5, 2, Mth.PI / 2, 0, 0));
            var leg = CubeListBuilder.create().texOffs(40, 16).addBox(-2, 0, -2, 4, 6, 4, new CubeDeformation(.5F));
            root.addOrReplaceChild("right_hind_leg", leg, PartPose.offset(-3, 12, 7));
            root.addOrReplaceChild("left_hind_leg", leg, PartPose.offset(3, 12, 7));
            root.addOrReplaceChild("right_front_leg", leg, PartPose.offset(-3, 12, -5));
            root.addOrReplaceChild("left_front_leg", leg, PartPose.offset(3, 12, -5));
            return LayerDefinition.create(mesh, 64, 64).bakeRoot();
        }

        @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, WarpedAnimal mob,
                float step, float weight, float partial, float age, float yaw, float pitch) {
            if (mob.isInvisible()) return;
            ResourceLocation skin = texture;
            Fleece wool = plain;
            if (player != null && !mob.victimId().isEmpty() && !mob.victimName().isEmpty()) {
                var cached = skins.get(mob);
                if (cached == null || !cached.id.equals(mob.victimId())) {
                    cached = new VictimSkin(mob.victimId(), mob.victimName());
                    skins.put(mob, cached);
                }
                wool = player;
                skin = cached.skin;
            }
            float red = 1, green = 1, blue = 1;
            if (mob.hasCustomName() && "jeb_".equals(mob.getCustomName().getString())) {
                int index = mob.tickCount / 25 + mob.getId();
                float phase = (mob.tickCount % 25 + partial) / 25;
                float[] a = Sheep.getColorArray(DyeColor.byId(index & 15));
                float[] b = Sheep.getColorArray(DyeColor.byId((index + 1) & 15));
                red = Mth.lerp(phase, a[0], b[0]);
                green = Mth.lerp(phase, a[1], b[1]);
                blue = Mth.lerp(phase, a[2], b[2]);
            }
            coloredCutoutModelCopyLayerRender(getParentModel(), wool, skin, pose, buffers, light, mob, step, weight,
                    age, yaw, pitch, partial, red, green, blue);
        }
    }
    private static final class VictimSkin {
        final String id;
        ResourceLocation skin;
        VictimSkin(String id, String name) {
            this.id = id;
            UUID uuid = UUID.fromString(id);
            skin = DefaultPlayerSkin.getDefaultSkin(uuid);
            Minecraft.getInstance().getSkinManager().registerSkins(new GameProfile(uuid, name), (kind, path, data) -> {
                if (kind == MinecraftProfileTexture.Type.SKIN) skin = path;
            }, true);
        }
    }
}
