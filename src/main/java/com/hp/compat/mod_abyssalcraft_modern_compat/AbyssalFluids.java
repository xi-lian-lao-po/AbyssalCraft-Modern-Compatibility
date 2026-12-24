package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.*;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.*;
import net.minecraftforge.registries.*;

final class AbyssalFluids {
    private static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, Catalog.NS);
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(ForgeRegistries.FLUIDS, Catalog.NS);
    static final Family CORAL = new Family("liquidcoralium", "cwater", "cwater", 3000, 1000, 350, 15);
    static final Family ANTI = new Family("liquidantimatter", "antiwater", "anti", 4000, 1500, 100, 7);

    static void register(IEventBus bus) { TYPES.register(bus); FLUIDS.register(bus); }
    static Family family(String id) {
        return switch (id) { case "cwater" -> CORAL; case "antiwater" -> ANTI; default -> null; };
    }

    static final class Family {
        final RegistryObject<FlowingFluid> source;
        final RegistryObject<FlowingFluid> moving;
        private final RegistryObject<FluidType> type;
        private final String block;
        private final int light;
        private final int delay;

        private Family(String id, String block, String sprite, int density, int viscosity, int temperature, int light) {
            this.block = block;
            this.light = light;
            delay = Math.max(1, viscosity / 200);
            type = TYPES.register(id, () -> new FluidType(FluidType.Properties.create().descriptionId("fluid." + id)
                    .density(density).temperature(temperature).viscosity(viscosity).lightLevel(light)
                    .canSwim(true).canDrown(true).canConvertToSource(false)) {
                @Override public void initializeClient(Consumer<IClientFluidTypeExtensions> output) {
                    output.accept(new IClientFluidTypeExtensions() {
                        @Override public ResourceLocation getStillTexture() {
                            return ResourceLocation.fromNamespaceAndPath(Catalog.NS, "block/" + sprite + "_still");
                        }
                        @Override public ResourceLocation getFlowingTexture() {
                            return ResourceLocation.fromNamespaceAndPath(Catalog.NS, "block/" + sprite + "_flow");
                        }
                    });
                }
            });
            source = FLUIDS.register(id, () -> new ForgeFlowingFluid.Source(properties()) {
                @Override protected void spread(Level level, BlockPos pos, FluidState state) {
                    react(level, pos, Family.this);
                    super.spread(level, pos, state);
                }
            });
            moving = FLUIDS.register("flowing_" + id, () -> new ForgeFlowingFluid.Flowing(properties()) {
                @Override protected void spread(Level level, BlockPos pos, FluidState state) {
                    react(level, pos, Family.this);
                    super.spread(level, pos, state);
                }
            });
        }
        private ForgeFlowingFluid.Properties properties() {
            return new ForgeFlowingFluid.Properties(type, () -> source.get(), () -> moving.get())
                    .block(() -> (LiquidBlock)Vegetation.block(block)).bucket(() -> Materials.items.get(block).get())
                    .explosionResistance(500).tickRate(delay);
        }
        BucketItem bucket() {
            return new BucketItem(source, new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)) {
                @Override public String getDescriptionId() { return "block." + Catalog.NS + "." + block; }
            };
        }
    }

    static final class Pool extends LiquidBlock {
        private final Family family;
        Pool(Family family) {
            super(family.source, Properties.of().mapColor(family == CORAL ? MapColor.COLOR_LIGHT_BLUE : MapColor.COLOR_BLACK)
                    .replaceable().noCollission().strength(100, 500).lightLevel(state -> family.light)
                    .pushReaction(PushReaction.DESTROY).noLootTable().liquid().sound(SoundType.EMPTY));
            this.family = family;
        }
        @Override public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
            if (level instanceof ServerLevel && family == CORAL && protectedOcean(level, pos)) {
                level.setBlockAndUpdate(pos, Blocks.COBBLESTONE.defaultBlockState());
                return;
            }
            super.onPlace(state, level, pos, old, moving);
        }
        @Override public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
            if (level.isClientSide) return;
            if (family == ANTI && entity instanceof ItemEntity && SurfaceOres.DISSOLVE_ITEMS.get()) {
                entity.discard();
                return;
            }
            if (!(entity instanceof LivingEntity living)) return;
            if (family == CORAL) {
                var effect = Afflictions.CORAL.get();
                if (!living.hasEffect(effect) && !effect.immune(living)) living.addEffect(new MobEffectInstance(effect, 200));
            } else if (!Afflictions.ANTI.get().immune(living)) {
                for (MobEffect effect : DEBUFFS) living.addEffect(new MobEffectInstance(effect, 400));
                living.addEffect(new MobEffectInstance(Afflictions.ANTI.get(), 200));
            }
        }
    }

    private static final List<MobEffect> DEBUFFS = List.of(MobEffects.MOVEMENT_SLOWDOWN, MobEffects.BLINDNESS,
            MobEffects.WEAKNESS, MobEffects.HUNGER, MobEffects.NIGHT_VISION);
    private static final Direction[] CONTACT = {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static final Map<TagKey<Block>, String> REACTIONS = new LinkedHashMap<>();
    static {
        for (String id : Catalog.lines("transmutation"))
            REACTIONS.put(TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Catalog.NS, "transmutation/" + id)), id);
    }
    private static boolean protectedOcean(Level level, BlockPos pos) {
        return !SurfaceOres.POLLUTE_OCEAN.get() && level.getBiome(pos).is(BiomeTags.IS_OCEAN);
    }

    // 液体反应随流体刻执行，避免方块更新递归扩散，也不越界加载其他区块。
    private static void react(Level level, BlockPos origin, Family fluid) {
        if (!(level instanceof ServerLevel world)) return;
        if (fluid == CORAL && !SurfaceOres.TRANSMUTE.get()
                && !level.dimension().location().toString().equals(GatewayRoute.WORLDS.get(1))) return;
        for (Direction direction : CONTACT) {
            BlockPos pos = origin.relative(direction);
            if (!world.hasChunkAt(pos)) continue;
            BlockState state = world.getBlockState(pos);
            if (state.isAir() || state.hasBlockEntity()) continue;
            if (state.getBlock() instanceof LiquidBlock) {
                if (state.getFluidState().getType().isSame(fluid.source.get())) continue;
                if (fluid == ANTI) {
                    Block replacement = state.getBlock() instanceof Pool ? Vegetation.block("cstone")
                            : state.getFluidState().is(FluidTags.LAVA) ? Blocks.OBSIDIAN
                            : state.getFluidState().is(FluidTags.WATER) ? Blocks.PACKED_ICE : null;
                    if (replacement != null) world.setBlockAndUpdate(pos, replacement.defaultBlockState());
                } else if (!(state.getBlock() instanceof Pool)) {
                    world.setBlockAndUpdate(pos, Vegetation.block("cwater").defaultBlockState());
                    if (SurfaceOres.UPWARD_CORAL.get()) {
                        var above = world.getBlockState(pos.above());
                        if (!above.hasBlockEntity() && above.getBlock() instanceof LiquidBlock && !(above.getBlock() instanceof Pool))
                            world.setBlockAndUpdate(pos.above(), Vegetation.block("cwater").defaultBlockState());
                    }
                }
                continue;
            }
            if (fluid == ANTI || !state.getFluidState().isEmpty() || state.is(Blocks.COBBLESTONE) && protectedOcean(world, pos)) continue;
            var key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
            if (key != null && Catalog.NS.equals(key.getNamespace()) && REACTIONS.containsValue(key.getPath())) continue;
            for (var entry : REACTIONS.entrySet()) if (state.is(entry.getKey())) {
                world.setBlockAndUpdate(pos, Vegetation.block(entry.getValue()).defaultBlockState());
                break;
            }
        }
    }
}
