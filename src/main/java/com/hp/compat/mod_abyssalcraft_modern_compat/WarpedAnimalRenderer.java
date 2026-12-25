package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.animal.chicken.AdultChickenModel;
import net.minecraft.client.model.animal.cow.CowModel;
import net.minecraft.client.model.animal.pig.PigModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ChickenRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.DyeColor;

final class WarpedAnimalRenderer extends MobRenderer<WarpedAnimal, WarpedAnimalRenderer.State, EntityModel<WarpedAnimalRenderer.State>> {
    private final Identifier skin;

    static final class State extends LivingEntityRenderState {
        boolean demon;
        float headEatY;
        float headEatAngle;
        float flap;
        float flapSpeed;
        String victimId = "";
        String victimName = "";
        boolean isJeb;
        int entityId;
    }

    WarpedAnimalRenderer(EntityRendererProvider.Context context, String id) {
        super(context, model(context, id), id.endsWith("sheep") ? .7F : .5F);
        boolean demon = id.startsWith("demon");
        String name = id.substring(demon ? 5 : 4);
        String path = switch (name) {
            case "pig" -> "pig/pig_temperate";
            case "cow" -> "cow/cow_temperate";
            case "sheep" -> "sheep/sheep";
            default -> "chicken/chicken_temperate";
        };
        skin = demon ? Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/demon_" + name + ".png")
                : Identifier.fromNamespaceAndPath("minecraft", "textures/entity/" + path + ".png");
        if (name.equals("sheep")) addLayer(new Wool(this, context, demon));
    }

    @SuppressWarnings("unchecked")
    private static EntityModel<State> model(EntityRendererProvider.Context context, String id) {
        if (id.endsWith("pig")) return (EntityModel<State>)(EntityModel<?>)new PigModel(context.bakeLayer(ModelLayers.PIG));
        if (id.endsWith("cow")) return (EntityModel<State>)(EntityModel<?>)new CowModel(context.bakeLayer(ModelLayers.COW));
        if (id.endsWith("chicken")) return new Fowl(context.bakeLayer(ModelLayers.CHICKEN));
        return new Fleece(context.bakeLayer(ModelLayers.SHEEP));
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(WarpedAnimal mob, State state, float tick) {
        super.extractRenderState(mob, state, tick);
        state.demon = mob.demon;
        int time = mob.grazing;
        float down = time <= 0 ? 0 : time < 4 ? (time - tick) / 4 : time <= 36 ? 1 : (40 - time + tick) / 4;
        state.headEatY = 6 + down * 9;
        state.headEatAngle = time > 4 && time <= 36
                ? Mth.PI / 5 + Mth.PI * .07F * Mth.sin((time - 4 - tick) / 32 * 28.7F)
                : time > 0 ? Mth.PI / 5 : mob.getXRot(tick) * Mth.DEG_TO_RAD;
        if (mob.species == WarpedAnimal.Species.CHICKEN) {
            state.flap = Mth.lerp(tick, mob.lastFlap, mob.flap);
            state.flapSpeed = Mth.lerp(tick, mob.lastSpread, mob.spread);
        }
        state.victimId = mob.victimId();
        state.victimName = mob.victimName();
        state.isJeb = mob.hasCustomName() && "jeb_".equals(mob.getCustomName().getString());
        state.entityId = mob.getId();
    }

    @Override public Identifier getTextureLocation(State state) { return skin; }

    private static final class Fowl extends EntityModel<State> {
        private final AdultChickenModel delegate;
        private final ChickenRenderState scratch = new ChickenRenderState();
        Fowl(ModelPart root) {
            super(root);
            delegate = new AdultChickenModel(root);
        }
        @Override public void setupAnim(State state) {
            scratch.walkAnimationPos = state.walkAnimationPos;
            scratch.walkAnimationSpeed = state.walkAnimationSpeed;
            scratch.xRot = state.xRot;
            scratch.yRot = state.yRot;
            scratch.flap = state.flap;
            scratch.flapSpeed = state.flapSpeed;
            delegate.setupAnim(scratch);
        }
    }

    private static final class Fleece extends QuadrupedModel<State> {
        Fleece(ModelPart root) { super(root); }
        @Override public void setupAnim(State state) {
            super.setupAnim(state);
            head.y = state.headEatY;
            if (!state.demon) head.xRot = state.headEatAngle;
        }
    }

    private static final class Wool extends RenderLayer<State, EntityModel<State>> {
        private final Fleece plain, player;
        private final Identifier texture;
        private final Map<Integer, VictimSkin> skins = new WeakHashMap<>();

        Wool(WarpedAnimalRenderer renderer, EntityRendererProvider.Context context, boolean demon) {
            super(renderer);
            plain = new Fleece(context.bakeLayer(ModelLayers.SHEEP_WOOL));
            player = demon ? null : new Fleece(playerFleece());
            texture = demon ? Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/demon_sheep_fur.png")
                    : Identifier.fromNamespaceAndPath("minecraft", "textures/entity/sheep/sheep_wool.png");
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

        @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yaw, float pitch) {
            if (state.isInvisible) return;
            Identifier skin = texture;
            Fleece wool = plain;
            if (player != null && !state.victimId.isEmpty() && !state.victimName.isEmpty()) {
                var cached = skins.get(state.entityId);
                if (cached == null || !cached.id.equals(state.victimId)) {
                    cached = new VictimSkin(state.victimId, state.victimName);
                    skins.put(state.entityId, cached);
                }
                wool = player;
                skin = cached.skin;
            }
            int color = -1;
            if (state.isJeb) {
                int index = (int)state.ageInTicks / 25 + state.entityId;
                float phase = (state.ageInTicks % 25) / 25;
                int a = DyeColor.byId(index & 15).getTextureDiffuseColor();
                int b = DyeColor.byId((index + 1) & 15).getTextureDiffuseColor();
                color = ARGB.srgbLerp(phase, a, b);
            }
            coloredCutoutModelCopyLayerRender(wool, skin, pose, collector, light, state, color, 0);
        }
    }

    private static final class VictimSkin {
        final String id;
        volatile Identifier skin;
        VictimSkin(String id, String name) {
            this.id = id;
            UUID uuid = UUID.fromString(id);
            skin = DefaultPlayerSkin.get(uuid).body().texturePath();
            Minecraft.getInstance().getSkinManager().get(new GameProfile(uuid, name))
                    .thenAccept(opt -> opt.ifPresent(playerSkin -> skin = playerSkin.body().texturePath()));
        }
    }
}
