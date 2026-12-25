package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

final class ClientPalette {
    static void register(IEventBus bus, int[] colors) {
        bus.addListener((EntityRenderersEvent.AddLayers event) -> {
            for (PlayerSkin.Model skin : event.getSkins())
                if (event.getSkin(skin) instanceof PlayerRenderer renderer)
                    renderer.addLayer(new CoralPlayerLayer(renderer));
        });
        bus.addListener(RealmSky::register);
        bus.addListener((RegisterClientExtensionsEvent event) -> {
            for (var family : java.util.List.of(AbyssalFluids.CORAL, AbyssalFluids.ANTI)) {
                var still = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "block/" + family.sprite + "_still");
                var flow = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "block/" + family.sprite + "_flow");
                event.registerFluidType(new IClientFluidTypeExtensions() {
                    @Override public ResourceLocation getStillTexture() { return still; }
                    @Override public ResourceLocation getFlowingTexture() { return flow; }
                }, family.type.get());
            }
            event.registerItem(SamuraiArmor.INSTANCE,
                    Materials.items.get("dreadiumsamuraihelmet").get(),
                    Materials.items.get("dreadiumsamuraiplate").get(),
                    Materials.items.get("dreadiumsamurailegs").get(),
                    Materials.items.get("dreadiumsamuraiboots").get());
        });
        bus.addListener((RegisterMenuScreensEvent event) -> {
            event.register(Storage.CRYSTALLIZING.get(), ProcessingScreen::new);
            event.register(Storage.TRANSMUTING.get(), ProcessingScreen::new);
            event.register(Storage.MATERIALIZING.get(), MatterScreen::new);
            event.register(Storage.ENGRAVING.get(), EngraverScreen::new);
            event.register(Storage.BAG.get(), CrystalBagScreen::new);
            event.register(Storage.TOME.get(), TomeScreen::new);
            event.register(Storage.INSCRIBE.get(), SpellScreen::new);
            event.register(Storage.TRANSFORMING.get(), TransformerScreen::new);
            event.register(Storage.ENERGY_MENU.get(), EnergyScreen::new);
            event.register(Storage.DEPOSITION.get(), DepositionScreen::new);
            event.register(Storage.RENDING_MENU.get(), EnergyScreen::new);
            event.register(Storage.FILTER.get(), SpiritScreen::new);
        });
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                AbyssalMobs.SHADOWS.forEach((form, type) ->
                        event.registerEntityRenderer(type.get(), context -> new ShadowRenderer(context, form))));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(AbyssalMobs.ZOMBIE.get(), AbyssalZombieRenderer::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(AbyssalMobs.REMNANT.get(), RemnantRenderer::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(AbyssalMobs.MINION.get(), RemnantRenderer.GuardRenderer::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(AbyssalMobs.GHOUL.get(), GhoulRenderer::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(AbyssalMobs.DEPTHS.get(), GhoulRenderer::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(AbyssalMobs.GOLIATH.get(), GoliathRenderer::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerEntityRenderer(AbyssalMobs.SQUID.get(), CoralSquidRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.INK.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        });
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(Storage.GHOUL_HEAD.get(), GhoulRenderer.Head::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(Storage.ENCOUNTER.get(), JzaharEffigy::new));
        bus.addListener((RegisterParticleProvidersEvent event) ->
                event.registerSpriteSet(Storage.STREAM.get(), EnergyMote.Provider::new));
        bus.addListener((RegisterParticleProvidersEvent event) ->
                event.registerSpriteSet(Storage.CORAL_DUST.get(), CoralDust.Provider::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(Storage.ENERGY.get(), EnergyPedestalRenderer::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(Storage.RITUAL.get(), RitualRenderer::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(OblivionCore.TYPE.get(), CoreRenderer::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(OblivionCore.BOMB.get(), CoreRenderer::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(PowerstoneTracker.TYPE.get(), context ->
                        new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(context, 1, true)));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(CoralArrow.TYPE.get(), context ->
                        new net.minecraft.client.renderer.entity.ArrowRenderer<CoralArrow>(context) {
                            private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/corarrow.png");
                            @Override public ResourceLocation getTextureLocation(CoralArrow entity) { return SKIN; }
                        }));
        bus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> {
            for (var family : java.util.List.of(AbyssalFluids.CORAL, AbyssalFluids.ANTI)) {
                var translucent = net.minecraft.client.renderer.RenderType.translucent();
                net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(family.source.get(), translucent);
                net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(family.moving.get(), translucent);
            }
            ItemProperties.register(Materials.items.get("configurator").get(), ResourceLocation.parse("mode"),
                    (stack, world, owner, seed) -> SpiritTablet.mode(stack) * 0.5F);
            ItemProperties.register(Materials.items.get("staff").get(), ResourceLocation.fromNamespaceAndPath(Catalog.NS, "mode"),
                    (stack, world, owner, seed) -> GatekeeperStaff.rending(stack) ? 1 : 0);
            ItemProperties.register(Materials.items.get("interdimensionalcage").get(), ResourceLocation.parse("captured"),
                    (stack, world, owner, seed) -> DimensionalCage.occupied(stack) ? 1 : 0);
            ItemProperties.register(Materials.items.get("stonetablet").get(), ResourceLocation.parse("cursed"),
                    (stack, world, owner, seed) -> StoneTablet.cursed(stack) ? 1 : 0);
            for (String variant : java.util.List.of("basic", "lesser", "moderate", "greater"))
                ItemProperties.register(Materials.items.get("scroll_" + variant).get(), ResourceLocation.parse("inscribed"),
                        (stack, world, owner, seed) -> StackData.has(stack, "Spell") ? 1 : 0);
            var bow = Materials.items.get("corbow").get();
            ItemProperties.register(bow, ResourceLocation.parse("pulling"), (stack, world, owner, seed) ->
                    owner != null && owner.isUsingItem() && owner.getUseItem() == stack ? 1 : 0);
            ItemProperties.register(bow, ResourceLocation.parse("pull"), (stack, world, owner, seed) ->
                    owner != null && owner.getUseItem().is(bow) ? (stack.getUseDuration(owner) - owner.getUseItemRemainingTicks()) / 20F : 0F);
            for (String name : java.util.List.of("coralium_antidote", "dread_antidote"))
                ItemProperties.register(Materials.items.get(name).get(), ResourceLocation.parse("content"),
                        (stack, level, entity, seed) -> Antidote.appearance(stack));
        }));
        ToolKeys.register(bus);
        ClientKnowledge.register();
        bus.addListener((RegisterParticleProvidersEvent event) ->
                event.registerSpriteSet(Storage.VOID_DUST.get(), VoidDust.Provider::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerEntityRenderer(AbyssalMobs.OFFSPRING.get(), DarkOffspringRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.ACID.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.SHOGGOTH.get(), ShoggothRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.ASORAH.get(), ctx -> new AbyssDragonRenderer(ctx, true));
            event.registerEntityRenderer(AbyssalMobs.JZAHAR.get(), JzaharRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.ESSENCE.get(), net.minecraft.client.renderer.entity.ItemEntityRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.BLACK_HOLE.get(), JzaharRenderer.Force::new);
            event.registerEntityRenderer(AbyssalMobs.IMPLOSION.get(), JzaharRenderer.Force::new);
            event.registerEntityRenderer(AbyssalMobs.SPECTRAL.get(), ctx -> new AbyssDragonRenderer(ctx, false));
            AntiRenderers.register(event);
            AbyssalMobs.ANIMALS.forEach((id, type) ->
                    event.registerEntityRenderer(type.get(), ctx -> new WarpedAnimalRenderer(ctx, id)));
            event.registerEntityRenderer(AbyssalMobs.CHAGAROTH.get(), ChagarothRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.CHARGE.get(), DreadedChargeRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.SLUG.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.DREAD_SPAWN.get(), context -> new DreadSpawnRenderer(context, 1));
            event.registerEntityRenderer(AbyssalMobs.GREATER.get(), context -> new DreadSpawnRenderer(context, 2));
            event.registerEntityRenderer(AbyssalMobs.BEAST.get(), context -> new DreadSpawnRenderer(context, 3));
            event.registerEntityRenderer(AbyssalMobs.ABY_GOLEM.get(), ctx -> new GolemRenderer<>(ctx, false));
            event.registerEntityRenderer(AbyssalMobs.DREAD_GOLEM.get(), ctx -> new GolemRenderer<>(ctx, true));
            event.registerEntityRenderer(AbyssalMobs.DREADLING.get(), GolemRenderer.Dreadling::new);
            event.registerEntityRenderer(AbyssalMobs.FIST.get(), context -> new DreadServantRenderer<>(context, false));
            event.registerEntityRenderer(AbyssalMobs.SPAWN.get(), context -> new DreadServantRenderer<>(context, true));
        });
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(AbyssalMobs.GUARD.get(), DreadguardRenderer::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(AbyssalMobs.SACTHOTH.get(), SacthothRenderer::new));
        bus.addListener((RegisterParticleProvidersEvent event) ->
                event.registerSpriteSet(Storage.BLUE_FLAME.get(), net.minecraft.client.particle.FlameParticle.Provider::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(AbyssalMobs.SPIRIT.get(), net.minecraft.client.renderer.entity.ItemEntityRenderer::new));
        bus.addListener((RegisterGuiLayersEvent event) ->
                event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS,
                        ResourceLocation.fromNamespaceAndPath(Catalog.NS, "depths_helmet"),
                        (graphics, deltaTracker) -> helmet(graphics)));
        bus.addListener((RegisterColorHandlersEvent.Item event) -> {
            for (String id : Scroll.TYPES.subList(0, 4))
                event.register((stack, layer) -> FastColor.ARGB32.opaque(layer == 1 ? Scroll.color(stack) : 0xffffff),
                        Materials.items.get(id).get());
        });
        bus.addListener((RegisterColorHandlersEvent.Item event) -> Catalog.CRYSTALS.forEach((id, crystal) ->
                event.register((stack, layer) -> FastColor.ARGB32.opaque(colors[crystal.index()]),
                        Materials.items.get(id).get())));
        bus.addListener((RegisterColorHandlersEvent.Block event) -> Catalog.CRYSTALS.forEach((id, crystal) -> {
            if (Catalog.BLOCKS.contains(id)) event.register((state, world, pos, layer) ->
                    colors[crystal.index()], Materials.blocks.get(id).get());
        }));
    }

    private static final ResourceLocation BLUR = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/misc/coraliumblur.png");

    private static void helmet(GuiGraphics graphics) {
        var client = Minecraft.getInstance();
        if (client.player == null || !client.options.getCameraType().isFirstPerson() ||
                Outfit.wearing(client.player, EquipmentSlot.HEAD) != Outfit.DEPTHS) return;
        int w = graphics.guiWidth(), h = graphics.guiHeight();
        com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
        com.mojang.blaze3d.systems.RenderSystem.depthMask(false);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        try {
            graphics.setColor(1, 1, 1, ModuleOption.overlay.get().floatValue());
            graphics.blit(BLUR, 0, 0, -90, 0F, 0F, w, h, w, h);
        } finally {
            graphics.setColor(1, 1, 1, 1);
            com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
            com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
            com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        }
    }
}
