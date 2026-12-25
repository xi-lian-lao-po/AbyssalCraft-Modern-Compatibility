package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.SpiderEyesLayer;
import net.minecraft.util.Mth;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.*;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class AntiRenderers {
    static ResourceLocation skin(String name) {
        return ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/anti/" + name + ".png");
    }
    static final ResourceLocation GHOUL = skin("depths_ghoul");
    private static final class ZombieBody extends AbstractZombieModel<AntiUndead> {
        ZombieBody(net.minecraft.client.model.geom.ModelPart part) { super(part); }
        @Override public boolean isAggressive(AntiUndead mob) { return mob.isAggressive(); }
    }
    private static final class ZombieSkin extends HumanoidMobRenderer<AntiUndead, ZombieBody> {
        private final ResourceLocation texture;
        ZombieSkin(EntityRendererProvider.Context ctx, boolean abyssal) {
            super(ctx, new ZombieBody(abyssal ? LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 32).bakeRoot()
                    : ctx.bakeLayer(ModelLayers.ZOMBIE)), .5F);
            texture = skin(abyssal ? "abyssal_zombie" : "zombie");
            addLayer(new HumanoidArmorLayer<>(this, new ZombieBody(ctx.bakeLayer(ModelLayers.ZOMBIE_INNER_ARMOR)),
                    new ZombieBody(ctx.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR)), ctx.getModelManager()));
        }
        @Override public ResourceLocation getTextureLocation(AntiUndead mob) { return texture; }
    }
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbyssalMobs.ANTI_GHOUL.get(), GhoulRenderer::new);
        event.registerEntityRenderer(AbyssalMobs.ANTI_ZOMBIE.get(), ctx -> new ZombieSkin(ctx, false));
        event.registerEntityRenderer(AbyssalMobs.ANTI_ABYSSALZOMBIE.get(), ctx -> new ZombieSkin(ctx, true));
        event.registerEntityRenderer(AbyssalMobs.ANTI_SPIDER.get(), ctx ->
                new MobRenderer<AntiSpider, SpiderModel<AntiSpider>>(ctx, new SpiderModel<>(ctx.bakeLayer(ModelLayers.SPIDER)), 1) {
                    private final ResourceLocation skin = skin("spider");
                    {
                        addLayer(new SpiderEyesLayer<>(this) {
                            private final RenderType eyes = RenderType.eyes(skin("spider_eyes"));
                            @Override public RenderType renderType() { return eyes; }
                        });
                    }
                    @Override protected float getFlipDegrees(AntiSpider mob) { return 180; }
                    @Override public ResourceLocation getTextureLocation(AntiSpider mob) { return skin; }
                });
        event.registerEntityRenderer(AbyssalMobs.ANTI_CREEPER.get(), ctx ->
                new MobRenderer<AntiCreeper, CreeperModel<AntiCreeper>>(ctx, new CreeperModel<>(ctx.bakeLayer(ModelLayers.CREEPER)), .5F) {
                    private final ResourceLocation skin = skin("creeper");
                    @Override protected void scale(AntiCreeper mob, PoseStack pose, float partial) {
                        float f = mob.flash(partial);
                        float pulse = 1 + Mth.sin(f * 100) * f * .01F;
                        f = Mth.clamp(f, 0, 1);
                        f *= f;
                        f *= f;
                        float width = (1 + .4F * f) * pulse;
                        pose.scale(width, (1 + .1F * f) / pulse, width);
                    }
                    @Override protected float getWhiteOverlayProgress(AntiCreeper mob, float partial) {
                        float f = mob.flash(partial);
                        return ((int)(f * 10) & 1) == 0 ? 0 : Mth.clamp(f * .2F, 0, 1);
                    }
                    @Override public ResourceLocation getTextureLocation(AntiCreeper mob) { return skin; }
                });
        event.registerEntityRenderer(AbyssalMobs.ANTI_PLAYER.get(), ctx ->
                new HumanoidMobRenderer<AntiFighter.Mirror, HumanoidModel<AntiFighter.Mirror>>(ctx,
                        new HumanoidModel<>(LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 32).bakeRoot()), .5F) {
                    private final ResourceLocation skin = skin("steve");
                    {
                        addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE_INNER_ARMOR)),
                                new HumanoidModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR)), ctx.getModelManager()));
                    }
                    @Override public ResourceLocation getTextureLocation(AntiFighter.Mirror mob) { return skin; }
                });
        event.registerEntityRenderer(AbyssalMobs.ANTI_SKELETON.get(), ctx ->
                new HumanoidMobRenderer<AntiFighter.Archer, SkeletonModel<AntiFighter.Archer>>(ctx,
                        new SkeletonModel<>(ctx.bakeLayer(ModelLayers.SKELETON)), .5F) {
                    private final ResourceLocation skin = skin("skeleton");
                    {
                        addLayer(new HumanoidArmorLayer<>(this, new SkeletonModel<>(ctx.bakeLayer(ModelLayers.SKELETON_INNER_ARMOR)),
                                new SkeletonModel<>(ctx.bakeLayer(ModelLayers.SKELETON_OUTER_ARMOR)), ctx.getModelManager()));
                    }
                    @Override public ResourceLocation getTextureLocation(AntiFighter.Archer mob) { return skin; }
                });
        event.registerEntityRenderer(AbyssalMobs.ANTI_BAT.get(), ctx -> new BatRenderer(ctx) {
            private final ResourceLocation skin = skin("bat");
            @Override public ResourceLocation getTextureLocation(Bat bat) { return skin; }
        });
        event.registerEntityRenderer(AbyssalMobs.ANTI_CHICKEN.get(), ctx -> new ChickenRenderer(ctx) {
            private final ResourceLocation skin = skin("chicken");
            @Override public ResourceLocation getTextureLocation(Chicken chicken) { return skin; }
        });
        event.registerEntityRenderer(AbyssalMobs.ANTI_COW.get(), ctx -> new CowRenderer(ctx) {
            private final ResourceLocation skin = skin("cow");
            @Override public ResourceLocation getTextureLocation(Cow cow) { return skin; }
        });
        event.registerEntityRenderer(AbyssalMobs.ANTI_PIG.get(), ctx ->
                new MobRenderer<Antimatter.Swine, PigModel<Antimatter.Swine>>(ctx, new PigModel<>(ctx.bakeLayer(ModelLayers.PIG)), .5F) {
                    private final ResourceLocation skin = skin("pig");
                    @Override public ResourceLocation getTextureLocation(Antimatter.Swine pig) { return skin; }
                });
    }
}
