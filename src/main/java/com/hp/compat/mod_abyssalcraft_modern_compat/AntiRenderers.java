package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.ambient.BatModel;
import net.minecraft.client.model.animal.chicken.AdultChickenModel;
import net.minecraft.client.model.animal.chicken.BabyChickenModel;
import net.minecraft.client.model.animal.cow.CowModel;
import net.minecraft.client.model.animal.pig.PigModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.monster.creeper.CreeperModel;
import net.minecraft.client.model.monster.skeleton.SkeletonModel;
import net.minecraft.client.model.monster.spider.SpiderModel;
import net.minecraft.client.model.monster.zombie.AbstractZombieModel;
import net.minecraft.client.renderer.entity.AgeableMobRenderer;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.BatRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.BatRenderState;
import net.minecraft.client.renderer.entity.state.ChickenRenderState;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class AntiRenderers {
    static Identifier skin(String name) {
        return Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/anti/" + name + ".png");
    }
    static final Identifier GHOUL = skin("depths_ghoul");
    private static final class ZombieBody extends AbstractZombieModel<ZombieRenderState> {
        ZombieBody(ModelPart part) { super(part); }
    }
    private static final class ZombieSkin extends HumanoidMobRenderer<AntiUndead, ZombieRenderState, ZombieBody> {
        private final Identifier texture;
        ZombieSkin(EntityRendererProvider.Context ctx, boolean abyssal) {
            super(ctx, new ZombieBody(abyssal ? LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 32).bakeRoot()
                    : ctx.bakeLayer(ModelLayers.ZOMBIE)),
                    new ZombieBody(ctx.bakeLayer(ModelLayers.ZOMBIE_BABY)), .5F);
            texture = skin(abyssal ? "abyssal_zombie" : "zombie");
            addLayer(new HumanoidArmorLayer<>(this,
                    ArmorModelSet.bake(ModelLayers.ZOMBIE_ARMOR, ctx.getModelSet(), ZombieBody::new),
                    ArmorModelSet.bake(ModelLayers.ZOMBIE_BABY_ARMOR, ctx.getModelSet(), ZombieBody::new),
                    ctx.getEquipmentRenderer()));
        }
        @Override public ZombieRenderState createRenderState() { return new ZombieRenderState(); }
        @Override public void extractRenderState(AntiUndead entity, ZombieRenderState state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            state.isAggressive = entity.isAggressive();
        }
        @Override public Identifier getTextureLocation(ZombieRenderState state) { return texture; }
    }
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbyssalMobs.ANTI_GHOUL.get(), GhoulRenderer::new);
        event.registerEntityRenderer(AbyssalMobs.ANTI_ZOMBIE.get(), ctx -> new ZombieSkin(ctx, false));
        event.registerEntityRenderer(AbyssalMobs.ANTI_ABYSSALZOMBIE.get(), ctx -> new ZombieSkin(ctx, true));
        event.registerEntityRenderer(AbyssalMobs.ANTI_SPIDER.get(), ctx -> {
            var skin = skin("spider");
            var eyes = ClientPalette.eyes(skin("spider_eyes"));
            return new MobRenderer<AntiSpider, LivingEntityRenderState, SpiderModel>(ctx, new SpiderModel(ctx.bakeLayer(ModelLayers.SPIDER)), 1) {
                {
                    addLayer(new EyesLayer<>(this) {
                        @Override public RenderType renderType() { return eyes; }
                    });
                }
                @Override public LivingEntityRenderState createRenderState() { return new LivingEntityRenderState(); }
                @Override protected float getFlipDegrees() { return 180; }
                @Override public Identifier getTextureLocation(LivingEntityRenderState state) { return skin; }
            };
        });
        event.registerEntityRenderer(AbyssalMobs.ANTI_CREEPER.get(), ctx -> {
            var skin = skin("creeper");
            return new MobRenderer<AntiCreeper, CreeperRenderState, CreeperModel>(ctx, new CreeperModel(ctx.bakeLayer(ModelLayers.CREEPER)), .5F) {
                @Override public CreeperRenderState createRenderState() { return new CreeperRenderState(); }
                @Override public void extractRenderState(AntiCreeper mob, CreeperRenderState state, float partial) {
                    super.extractRenderState(mob, state, partial);
                    state.swelling = mob.flash(partial);
                }
                @Override protected void scale(CreeperRenderState state, PoseStack pose) {
                    float f = state.swelling;
                    float pulse = 1 + Mth.sin(f * 100) * f * .01F;
                    f = Mth.clamp(f, 0, 1);
                    f *= f;
                    f *= f;
                    float width = (1 + .4F * f) * pulse;
                    pose.scale(width, (1 + .1F * f) / pulse, width);
                }
                @Override protected float getWhiteOverlayProgress(CreeperRenderState state) {
                    float f = state.swelling;
                    return ((int)(f * 10) & 1) == 0 ? 0 : Mth.clamp(f * .2F, 0, 1);
                }
                @Override public Identifier getTextureLocation(CreeperRenderState state) { return skin; }
            };
        });
        event.registerEntityRenderer(AbyssalMobs.ANTI_PLAYER.get(), ctx -> {
            var skin = skin("steve");
            return new HumanoidMobRenderer<AntiFighter.Mirror, HumanoidRenderState, HumanoidModel<HumanoidRenderState>>(ctx,
                    new HumanoidModel<>(LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 32).bakeRoot()), .5F) {
                {
                    addLayer(new HumanoidArmorLayer<>(this,
                            ArmorModelSet.bake(ModelLayers.ZOMBIE_ARMOR, ctx.getModelSet(), HumanoidModel::new),
                            ctx.getEquipmentRenderer()));
                }
                @Override public HumanoidRenderState createRenderState() { return new HumanoidRenderState(); }
                @Override public Identifier getTextureLocation(HumanoidRenderState state) { return skin; }
            };
        });
        event.registerEntityRenderer(AbyssalMobs.ANTI_SKELETON.get(), ctx -> {
            var skin = skin("skeleton");
            return new HumanoidMobRenderer<AntiFighter.Archer, SkeletonRenderState, SkeletonModel<SkeletonRenderState>>(ctx,
                    new SkeletonModel<>(ctx.bakeLayer(ModelLayers.SKELETON)), .5F) {
                {
                    addLayer(new HumanoidArmorLayer<>(this,
                            ArmorModelSet.bake(ModelLayers.SKELETON_ARMOR, ctx.getModelSet(), SkeletonModel::new),
                            ctx.getEquipmentRenderer()));
                }
                @Override public SkeletonRenderState createRenderState() { return new SkeletonRenderState(); }
                @Override public void extractRenderState(AntiFighter.Archer entity, SkeletonRenderState state, float partialTicks) {
                    super.extractRenderState(entity, state, partialTicks);
                    state.isAggressive = entity.isAggressive();
                }
                @Override public Identifier getTextureLocation(SkeletonRenderState state) { return skin; }
            };
        });
        event.registerEntityRenderer(AbyssalMobs.ANTI_BAT.get(), ctx -> {
            var skin = skin("bat");
            return new BatRenderer(ctx) {
                @Override public Identifier getTextureLocation(BatRenderState state) { return skin; }
            };
        });
        event.registerEntityRenderer(AbyssalMobs.ANTI_CHICKEN.get(), ctx -> {
            var skin = skin("chicken");
            return new AgeableMobRenderer<Antimatter.Hen, ChickenRenderState, net.minecraft.client.model.animal.chicken.ChickenModel>(ctx,
                    new AdultChickenModel(ctx.bakeLayer(ModelLayers.CHICKEN)),
                    new BabyChickenModel(ctx.bakeLayer(ModelLayers.CHICKEN_BABY)), .3F) {
                @Override public ChickenRenderState createRenderState() { return new ChickenRenderState(); }
                @Override public void extractRenderState(Antimatter.Hen entity, ChickenRenderState state, float partialTicks) {
                    super.extractRenderState(entity, state, partialTicks);
                    state.flap = Mth.lerp(partialTicks, entity.oFlap, entity.flap);
                    state.flapSpeed = Mth.lerp(partialTicks, entity.oFlapSpeed, entity.flapSpeed);
                }
                @Override public Identifier getTextureLocation(ChickenRenderState state) { return skin; }
            };
        });
        event.registerEntityRenderer(AbyssalMobs.ANTI_COW.get(), ctx -> {
            var skin = skin("cow");
            return new AgeableMobRenderer<Antimatter.Bovine, LivingEntityRenderState, CowModel>(ctx,
                    new CowModel(ctx.bakeLayer(ModelLayers.COW)),
                    new CowModel(ctx.bakeLayer(ModelLayers.COW_BABY)), .7F) {
                @Override public LivingEntityRenderState createRenderState() { return new LivingEntityRenderState(); }
                @Override public Identifier getTextureLocation(LivingEntityRenderState state) { return skin; }
            };
        });
        event.registerEntityRenderer(AbyssalMobs.ANTI_PIG.get(), ctx -> {
            var skin = skin("pig");
            return new AgeableMobRenderer<Antimatter.Swine, LivingEntityRenderState, PigModel>(ctx,
                    new PigModel(ctx.bakeLayer(ModelLayers.PIG)),
                    new PigModel(ctx.bakeLayer(ModelLayers.PIG_BABY)), .5F) {
                @Override public LivingEntityRenderState createRenderState() { return new LivingEntityRenderState(); }
                @Override public Identifier getTextureLocation(LivingEntityRenderState state) { return skin; }
            };
        });
    }
}
