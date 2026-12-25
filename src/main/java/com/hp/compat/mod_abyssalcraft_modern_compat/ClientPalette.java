package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterConditionalItemModelPropertyEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.jspecify.annotations.Nullable;

final class ClientPalette {
    // 26.1.2 默认 EYES 管线改为透明度混合；此处注册加法混合发光管线以保持无白框亮眼效果。
    static final RenderPipeline EYES_ADDITIVE = RenderPipelines.EYES.toBuilder()
            .withLocation(Identifier.fromNamespaceAndPath(Catalog.NS, "pipeline/eyes_additive"))
            .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE)).build();

    static RenderType eyes(Identifier texture) {
        return RenderType.create("abyssalcraft_eyes_" + texture.getPath(), RenderSetup.builder(EYES_ADDITIVE)
                .withTexture("Sampler0", texture).sortOnUpload().createRenderSetup());
    }

    private static final class ScrollTint implements ItemTintSource {
        static final ScrollTint INSTANCE = new ScrollTint();
        static final MapCodec<ScrollTint> CODEC = MapCodec.unit(INSTANCE);
        @Override public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
            return ARGB.opaque(Scroll.color(stack));
        }
        @Override public MapCodec<? extends ItemTintSource> type() { return CODEC; }
    }

    private record FlagProperty(java.util.function.Predicate<ItemStack> test, MapCodec<FlagProperty> codec) implements ConditionalItemModelProperty {
        @Override public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext ctx) {
            return test.test(stack);
        }
        @Override public MapCodec<? extends ConditionalItemModelProperty> type() { return codec; }
    }

    private record ValueProperty(java.util.function.ToDoubleFunction<ItemStack> getter, MapCodec<ValueProperty> codec) implements RangeSelectItemModelProperty {
        @Override public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
            return (float)getter.applyAsDouble(stack);
        }
        @Override public MapCodec<? extends RangeSelectItemModelProperty> type() { return codec; }
    }

    private static void flag(RegisterConditionalItemModelPropertyEvent event, String name, java.util.function.Predicate<ItemStack> test) {
        FlagProperty[] holder = new FlagProperty[1];
        MapCodec<FlagProperty> codec = MapCodec.unit(() -> holder[0]);
        holder[0] = new FlagProperty(test, codec);
        event.register(Identifier.fromNamespaceAndPath(Catalog.NS, name), codec);
    }

    private static void value(RegisterRangeSelectItemModelPropertyEvent event, String name, java.util.function.ToDoubleFunction<ItemStack> getter) {
        ValueProperty[] holder = new ValueProperty[1];
        MapCodec<ValueProperty> codec = MapCodec.unit(() -> holder[0]);
        holder[0] = new ValueProperty(getter, codec);
        event.register(Identifier.fromNamespaceAndPath(Catalog.NS, name), codec);
    }

    static void register(IEventBus bus, int[] colors, java.util.Map<String, byte[]> serverData) {
        TomeScreen.cacheRecipes(serverData);
        bus.addListener((RegisterRenderPipelinesEvent event) -> event.registerPipeline(EYES_ADDITIVE));
        bus.addListener((RegisterRenderStateModifiersEvent event) ->
                event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
                    @Override
                    public <T extends net.minecraft.world.entity.Avatar & net.minecraft.client.entity.ClientAvatarEntity> void accept(
                            T entity, net.minecraft.client.renderer.entity.state.AvatarRenderState state) {
                        state.setRenderData(CoralPlayerLayer.CORAL_KEY,
                                entity instanceof Player player && Afflictions.coralPlayer(player));
                    }
                }));
        bus.addListener((EntityRenderersEvent.AddLayers event) -> {
            for (PlayerModelType skin : event.getSkins()) {
                var renderer = event.getPlayerRenderer(skin);
                if (renderer != null) renderer.addLayer(new CoralPlayerLayer(renderer));
            }
        });
        bus.addListener(RealmSky::register);
        bus.addListener((RegisterPictureInPictureRenderersEvent event) ->
                event.register(TomeScreen.SitePipState.class, TomeScreen.SitePipRenderer::new));
        bus.addListener((RegisterColorHandlersEvent.ItemTintSources event) ->
                event.register(Identifier.fromNamespaceAndPath(Catalog.NS, "scroll_spell"), ScrollTint.CODEC));
        bus.addListener((RegisterConditionalItemModelPropertyEvent event) -> {
            flag(event, "staff_rending", GatekeeperStaff::rending);
            flag(event, "cage_captured", DimensionalCage::occupied);
            flag(event, "tablet_cursed", StoneTablet::cursed);
            flag(event, "scroll_inscribed", stack -> StackData.has(stack, "Spell"));
        });
        bus.addListener((RegisterRangeSelectItemModelPropertyEvent event) -> {
            value(event, "configurator_mode", stack -> SpiritTablet.mode(stack) * 0.5);
            value(event, "antidote_content", Antidote::appearance);
        });
        bus.addListener((RegisterFluidModelsEvent event) -> {
            for (var family : List.of(AbyssalFluids.CORAL, AbyssalFluids.ANTI)) {
                var still = new Material(Identifier.fromNamespaceAndPath(Catalog.NS, "block/" + family.sprite + "_still"));
                var flow = new Material(Identifier.fromNamespaceAndPath(Catalog.NS, "block/" + family.sprite + "_flow"));
                event.register(new FluidModel.Unbaked(still, flow, null, (net.neoforged.neoforge.client.fluid.FluidTintSource) null),
                        family.source.get(), family.moving.get());
            }
        });
        bus.addListener((RegisterClientExtensionsEvent event) -> {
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
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            AbyssalMobs.SHADOWS.forEach((form, type) ->
                    event.registerEntityRenderer(type.get(), context -> new ShadowRenderer(context, form)));
            event.registerEntityRenderer(AbyssalMobs.ZOMBIE.get(), AbyssalZombieRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.REMNANT.get(), RemnantRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.MINION.get(), RemnantRenderer.GuardRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.GHOUL.get(), GhoulRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.DEPTHS.get(), GhoulRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.GOLIATH.get(), GoliathRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.SQUID.get(), CoralSquidRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.INK.get(), ThrownItemRenderer::new);
            event.registerBlockEntityRenderer(Storage.GHOUL_HEAD.get(), GhoulRenderer.Head::new);
            event.registerBlockEntityRenderer(Storage.ENCOUNTER.get(), JzaharEffigy::new);
            event.registerBlockEntityRenderer(Storage.ENERGY.get(), EnergyPedestalRenderer::new);
            event.registerBlockEntityRenderer(Storage.RITUAL.get(), RitualRenderer::new);
            event.registerEntityRenderer(OblivionCore.TYPE.get(), CoreRenderer::new);
            event.registerEntityRenderer(OblivionCore.BOMB.get(), CoreRenderer::new);
            event.registerEntityRenderer(PowerstoneTracker.TYPE.get(), context ->
                    new ThrownItemRenderer<>(context, 1, true));
            event.registerEntityRenderer(CoralArrow.TYPE.get(), CoralArrowRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.OFFSPRING.get(), DarkOffspringRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.ACID.get(), ThrownItemRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.SHOGGOTH.get(), ShoggothRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.ASORAH.get(), ctx -> new AbyssDragonRenderer(ctx, true));
            event.registerEntityRenderer(AbyssalMobs.JZAHAR.get(), JzaharRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.ESSENCE.get(), ItemEntityRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.BLACK_HOLE.get(), JzaharRenderer.Force::new);
            event.registerEntityRenderer(AbyssalMobs.IMPLOSION.get(), JzaharRenderer.Force::new);
            event.registerEntityRenderer(AbyssalMobs.SPECTRAL.get(), ctx -> new AbyssDragonRenderer(ctx, false));
            AntiRenderers.register(event);
            AbyssalMobs.ANIMALS.forEach((id, type) ->
                    event.registerEntityRenderer(type.get(), ctx -> new WarpedAnimalRenderer(ctx, id)));
            event.registerEntityRenderer(AbyssalMobs.CHAGAROTH.get(), ChagarothRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.CHARGE.get(), DreadedChargeRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.SLUG.get(), ThrownItemRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.DREAD_SPAWN.get(), context -> new DreadSpawnRenderer(context, 1));
            event.registerEntityRenderer(AbyssalMobs.GREATER.get(), context -> new DreadSpawnRenderer(context, 2));
            event.registerEntityRenderer(AbyssalMobs.BEAST.get(), context -> new DreadSpawnRenderer(context, 3));
            event.registerEntityRenderer(AbyssalMobs.ABY_GOLEM.get(), ctx -> new GolemRenderer<>(ctx, false));
            event.registerEntityRenderer(AbyssalMobs.DREAD_GOLEM.get(), ctx -> new GolemRenderer<>(ctx, true));
            event.registerEntityRenderer(AbyssalMobs.DREADLING.get(), GolemRenderer.Dreadling::new);
            event.registerEntityRenderer(AbyssalMobs.FIST.get(), context -> new DreadServantRenderer<>(context, false));
            event.registerEntityRenderer(AbyssalMobs.SPAWN.get(), context -> new DreadServantRenderer<>(context, true));
            event.registerEntityRenderer(AbyssalMobs.GUARD.get(), DreadguardRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.SACTHOTH.get(), SacthothRenderer::new);
            event.registerEntityRenderer(AbyssalMobs.SPIRIT.get(), ItemEntityRenderer::new);
        });
        bus.addListener((RegisterParticleProvidersEvent event) -> {
            event.registerSpriteSet(Storage.STREAM.get(), EnergyMote.Provider::new);
            event.registerSpriteSet(Storage.CORAL_DUST.get(), CoralDust.Provider::new);
            event.registerSpriteSet(Storage.VOID_DUST.get(), VoidDust.Provider::new);
            event.registerSpriteSet(Storage.BLUE_FLAME.get(), net.minecraft.client.particle.FlameParticle.Provider::new);
        });
        ToolKeys.register(bus);
        ClientKnowledge.register();
        bus.addListener((RegisterGuiLayersEvent event) ->
                event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS,
                        Identifier.fromNamespaceAndPath(Catalog.NS, "depths_helmet"),
                        (graphics, deltaTracker) -> helmet(graphics)));
        bus.addListener((RegisterColorHandlersEvent.BlockTintSources event) -> Catalog.CRYSTALS.forEach((id, crystal) -> {
            if (Catalog.BLOCKS.contains(id)) event.register(
                    List.of(BlockTintSources.constant(ARGB.opaque(colors[crystal.index()]))),
                    Materials.blocks.get(id).get());
        }));
    }

    private static final class CoralArrowRenderer extends ArrowRenderer<CoralArrow, ArrowRenderState> {
        private static final Identifier SKIN = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/corarrow.png");
        CoralArrowRenderer(EntityRendererProvider.Context context) { super(context); }
        @Override public ArrowRenderState createRenderState() { return new ArrowRenderState(); }
        @Override protected Identifier getTextureLocation(ArrowRenderState state) { return SKIN; }
    }

    private static final Identifier BLUR = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/misc/coraliumblur.png");

    private static void helmet(GuiGraphicsExtractor graphics) {
        var client = Minecraft.getInstance();
        if (client.player == null || !client.options.getCameraType().isFirstPerson() ||
                Outfit.wearing(client.player, EquipmentSlot.HEAD) != Outfit.DEPTHS) return;
        int w = graphics.guiWidth(), h = graphics.guiHeight();
        int tint = ARGB.white(ModuleOption.overlay.get().floatValue());
        graphics.blit(RenderPipelines.GUI_TEXTURED, BLUR, 0, 0, 0F, 0F, w, h, w, h, tint);
    }
}
