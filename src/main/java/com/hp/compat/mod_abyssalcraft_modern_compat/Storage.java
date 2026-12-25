package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.items.wrapper.*;
import net.neoforged.neoforge.registries.*;

final class Storage {
    private static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, Catalog.NS);
    static final DeferredHolder<net.minecraft.core.particles.ParticleType<?>, net.minecraft.core.particles.SimpleParticleType> CORAL_DUST = PARTICLES.register("coral_dust",
            () -> new net.minecraft.core.particles.SimpleParticleType(false));
    static final DeferredHolder<net.minecraft.core.particles.ParticleType<?>, net.minecraft.core.particles.SimpleParticleType> STREAM = PARTICLES.register("pe_stream",
            () -> new net.minecraft.core.particles.SimpleParticleType(false));
    static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Catalog.NS);
    static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Catalog.NS);
    static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Catalog.NS);
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SpiritAltar.Controller>> SPIRIT_ALTAR = TILES.register("spirit_altar",
            () -> BlockEntityType.Builder.of(SpiritAltar.Controller::new, Materials.blocks.get("spirit_altar").get()).build(null));
    static final DeferredHolder<MenuType<?>, MenuType<SpiritMenu>> FILTER = MENUS.register("configurator",
            () -> IMenuTypeExtension.create(SpiritMenu::new));
    static final DeferredHolder<net.minecraft.core.particles.ParticleType<?>, net.minecraft.core.particles.SimpleParticleType> VOID_DUST = PARTICLES.register("void_dust",
            () -> new net.minecraft.core.particles.SimpleParticleType(false));
    static final DeferredHolder<net.minecraft.core.particles.ParticleType<?>, net.minecraft.core.particles.SimpleParticleType> BLUE_FLAME = PARTICLES.register("blue_flame",
            () -> new net.minecraft.core.particles.SimpleParticleType(false));
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Materializer.Machine>> MATERIALIZER = TILES.register("materializer",
            () -> BlockEntityType.Builder.of(Materializer.Machine::new, Materials.blocks.get("materializer").get()).build(null));
    static final DeferredHolder<MenuType<?>, MenuType<MatterMenu>> MATERIALIZING = MENUS.register("materializer",
            () -> new MenuType<>((id, inventory) -> new MatterMenu(id, inventory, new SimpleContainer(2)),
                    net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Box>> BOX = TILES.register("crate",
            () -> BlockEntityType.Builder.of(Box::new, Materials.blocks.get("crate").get()).build(null));
    static final DeferredHolder<MenuType<?>, MenuType<CrystalBag.Menu>> BAG = MENUS.register("crystalbag",
            () -> IMenuTypeExtension.create(CrystalBag.Menu::new));
    static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<FluidCrafting>> FLUID_CRAFTING = SERIALIZERS.register("fluid_crafting", FluidCrafting.Codec::new);
    static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<Upgrade>> UPGRADE = SERIALIZERS.register("bag_upgrade", UpgradeCodec::new);

    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Engraver.Machine>> ENGRAVER = TILES.register("engraver",
            () -> BlockEntityType.Builder.of(Engraver.Machine::new, Materials.blocks.get("engraver").get()).build(null));
    static final DeferredHolder<MenuType<?>, MenuType<EngraverMenu>> ENGRAVING = MENUS.register("engraver",
            () -> new MenuType<>((id, inventory) -> new EngraverMenu(id, inventory, new SimpleContainer(3), DataSlot.standalone()), net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));

    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ProcessingFurnace.Machine>> CRYSTALLIZER = TILES.register("crystallizer",
            () -> BlockEntityType.Builder.of(ProcessingFurnace.Machine::new, Materials.blocks.get("crystallizer").get()).build(null));
    static final DeferredHolder<MenuType<?>, MenuType<ProcessingMenu>> CRYSTALLIZING = MENUS.register("crystallizer",
            () -> new MenuType<>((id, inventory) -> new ProcessingMenu(id, inventory, new SimpleContainer(4), new SimpleContainerData(3)),
                    net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ProcessingFurnace.Machine>> TRANSMUTATOR = TILES.register("transmutator",
            () -> BlockEntityType.Builder.of(ProcessingFurnace.Machine::new, Materials.blocks.get("transmutator").get()).build(null));
    static final DeferredHolder<MenuType<?>, MenuType<ProcessingMenu>> TRANSMUTING = MENUS.register("transmutator",
            () -> new MenuType<>((id, inventory) -> new ProcessingMenu(id, inventory, new SimpleContainer(3), new SimpleContainerData(3)),
                    net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));

    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StateTransformer.Machine>> TRANSFORMER = TILES.register("statetransformer",
            () -> BlockEntityType.Builder.of(StateTransformer.Machine::new, Materials.blocks.get("statetransformer").get()).build(null));
    static final DeferredHolder<MenuType<?>, MenuType<TransformerMenu>> TRANSFORMING = MENUS.register("statetransformer",
            () -> new MenuType<>((id, inventory) -> new TransformerMenu(id, inventory, new SimpleContainer(50), new SimpleContainerData(2)),
                    net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));

    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RitualNode>> RITUAL = TILES.register("ritual_node",
            () -> BlockEntityType.Builder.of(RitualNode::new, Materials.blocks.get("ritualaltar").get(),
                    Materials.blocks.get("ritualpedestal").get()).build(null));
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EnergyNode>> ENERGY = TILES.register("energy_node",
            () -> BlockEntityType.Builder.of(EnergyNode::new,
                    Catalog.POWER.keySet().stream().map(id -> Materials.blocks.get(id).get()).toArray(Block[]::new)).build(null));
    static final DeferredHolder<MenuType<?>, MenuType<EnergyMenu>> ENERGY_MENU = MENUS.register("energycontainer",
            () -> new MenuType<>((id, inventory) -> new EnergyMenu(id, inventory, new SimpleContainer(2), new SimpleContainerData(4)),
                    net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));

    static final DeferredHolder<MenuType<?>, MenuType<EnergyMenu>> RENDING_MENU = MENUS.register("rendingpedestal",
            () -> new MenuType<>((id, inventory) -> new EnergyMenu(id, inventory, new SimpleContainer(6), new SimpleContainerData(12)),
                    net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));

    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GhoulHead.Tile>> GHOUL_HEAD = TILES.register("ghoul_head",
            () -> BlockEntityType.Builder.of(GhoulHead.Tile::new, Catalog.GHOUL_HEADS.stream()
                    .map(Vegetation::block).toArray(Block[]::new)).build(null));
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EncounterBlock.Trigger>> ENCOUNTER = TILES.register("encounter",
            () -> BlockEntityType.Builder.of(EncounterBlock.Trigger::new, Catalog.ENCOUNTERS.stream()
                    .map(Vegetation::block).toArray(Block[]::new)).build(null));
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PowerSite.Base>> SITE = TILES.register("multiblock",
            () -> BlockEntityType.Builder.of(PowerSite.Base::new, Materials.blocks.get("multiblock").get()).build(null));
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Statue.Source>> STATUE = TILES.register("statue",
            () -> BlockEntityType.Builder.of(Statue.Source::new, Catalog.BLOCKS.stream().filter(Catalog::activeStatue)
                    .map(id -> Materials.blocks.get(id).get()).toArray(Block[]::new)).build(null));
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Depositioner.Machine>> DEPOSITIONER = TILES.register("energydepositioner",
            () -> BlockEntityType.Builder.of(Depositioner.Machine::new, Materials.blocks.get("energydepositioner").get()).build(null));
    static final DeferredHolder<MenuType<?>, MenuType<DepositionMenu>> DEPOSITION = MENUS.register("energydepositioner",
            () -> new MenuType<>((id, inventory) -> new DepositionMenu(id, inventory, new SimpleContainer(2), new SimpleContainerData(2)),
                    net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));

    static final DeferredHolder<MenuType<?>, MenuType<SpellMenu>> INSCRIBE = MENUS.register("spellbook", () -> IMenuTypeExtension.create(SpellMenu::new));
    static final DeferredHolder<MenuType<?>, MenuType<Tome.Reader>> TOME = MENUS.register("necronomicon",
            () -> IMenuTypeExtension.create(Tome.Reader::new));

    static void register(IEventBus bus) {
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            Engraver.prepare();
            CrystalRecipes.prepare();
            Transmutation.prepare();
            MatterRecipes.prepare();
        }));
        bus.addListener((RegisterCapabilitiesEvent event) -> {
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, MATERIALIZER.get(),
                    (be, side) -> side == Direction.DOWN ? be : null);
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ENGRAVER.get(),
                    (be, side) -> side == null ? null : new SidedInvWrapper(be, side));
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CRYSTALLIZER.get(),
                    (be, side) -> side == null ? null : new SidedInvWrapper(be, side));
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, TRANSMUTATOR.get(),
                    (be, side) -> side == null ? null : new SidedInvWrapper(be, side));
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, TRANSFORMER.get(),
                    (be, side) -> side == null ? null : new SidedInvWrapper(be, side));
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, DEPOSITIONER.get(),
                    (be, side) -> side == null ? null : new SidedInvWrapper(be, side));
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ENERGY.get(),
                    (be, side) -> side == null ? null : new SidedInvWrapper(be, side));
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BOX.get(), (be, side) -> new InvWrapper(be));
        });
        NeoForge.EVENT_BUS.addListener(CrystalRecipes::classicFuel);
        PARTICLES.register(bus);
        TILES.register(bus);
        MENUS.register(bus);
        SERIALIZERS.register(bus);
    }

    static final class Crate extends BaseEntityBlock {
        Crate() { super(Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(3, 6)); }
        @Override protected MapCodec<? extends BaseEntityBlock> codec() { return MapCodec.unit(this); }
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Box(pos, state); }
        @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
        @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                                             BlockHitResult hit) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof Box box) player.openMenu(box);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        @Override public boolean hasAnalogOutputSignal(BlockState state) { return true; }
        @Override public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
            return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
        }
        @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
            if (!state.is(next.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof Box box) {
                Containers.dropContents(level, pos, box);
                level.updateNeighbourForOutputSignal(pos, this);
            }
            super.onRemove(state, level, pos, next, moving);
        }
    }

    static final class Box extends RandomizableContainerBlockEntity {
        private NonNullList<ItemStack> items = NonNullList.withSize(36, ItemStack.EMPTY);
        Box(BlockPos pos, BlockState state) { super(BOX.get(), pos, state); }
        @Override protected Component getDefaultName() { return Component.translatable("container.abyssalcraft.crate"); }
        @Override public int getContainerSize() { return 36; }
        @Override protected NonNullList<ItemStack> getItems() { return items; }
        @Override protected void setItems(NonNullList<ItemStack> entries) { items = entries; }
        @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            items = NonNullList.withSize(36, ItemStack.EMPTY);
            if (!tryLoadLootTable(tag)) ContainerHelper.loadAllItems(tag, items, registries);
        }
        @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            if (!trySaveLootTable(tag)) ContainerHelper.saveAllItems(tag, items, registries);
        }
        @Override protected AbstractContainerMenu createMenu(int window, Inventory inventory) {
            return new ChestMenu(MenuType.GENERIC_9x4, window, inventory, this, 4);
        }
    }

    // 在合成结果生成时拷贝，而非事后改写玩家背包，保证连续合成和自动合成使用同一份结果。
    static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<Upgrade>> TOME_UPGRADE = SERIALIZERS.register("tome_upgrade", UpgradeCodec::new);

    static final class Upgrade extends ShapedRecipe {
        Upgrade(ShapedRecipe recipe) {
            super(recipe.getGroup(), recipe.category(), recipe.pattern, recipe.getResultItem(RegistryAccess.EMPTY), recipe.showNotification());
        }
        @Override public RecipeSerializer<?> getSerializer() {
            return getResultItem(RegistryAccess.EMPTY).getItem() instanceof Tome ? TOME_UPGRADE.get() : UPGRADE.get();
        }
        @Override public ItemStack assemble(CraftingInput grid, HolderLookup.Provider registries) {
            var result = super.assemble(grid, registries);
            if (result.getCount() != 1) return ItemStack.EMPTY;
            if (result.getItem() instanceof Tome target) {
                boolean found = false;
                for (int i = 0; i < grid.size(); i++) {
                    var book = grid.getItem(i);
                    if (!(book.getItem() instanceof Tome from)) continue;
                    if (found || from.tier + 1 != target.tier) return ItemStack.EMPTY;
                    found = true;
                    target.store(result, from.energy(book));
                    String owner = StackData.getString(book, "owner");
                    if (!owner.isEmpty()) StackData.putString(result, "owner", owner);
                }
                return found ? result : ItemStack.EMPTY;
            }
            if (!(result.getItem() instanceof CrystalBag bag)) return ItemStack.EMPTY;
            ItemStack source = ItemStack.EMPTY;
            for (int i = 0; i < grid.size(); i++) {
                var input = grid.getItem(i);
                if (!(input.getItem() instanceof CrystalBag from)) continue;
                if (!source.isEmpty() || from.capacity >= bag.capacity) return ItemStack.EMPTY;
                source = input;
            }
            if (source.isEmpty()) return ItemStack.EMPTY;
            StackData.putInt(result, "InvSize", bag.capacity);
            if (!StackData.read(source).isEmpty())
                StackData.putTag(result, "ItemInventory", StackData.getList(source, "ItemInventory", 10).copy());
            return result;
        }
    }

    static final class UpgradeCodec implements RecipeSerializer<Upgrade> {
        private static final MapCodec<Upgrade> CODEC = RecipeSerializer.SHAPED_RECIPE.codec()
                .xmap(Upgrade::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, Upgrade> STREAM = RecipeSerializer.SHAPED_RECIPE.streamCodec()
                .map(Upgrade::new, recipe -> recipe);
        @Override public MapCodec<Upgrade> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, Upgrade> streamCodec() { return STREAM; }
    }
}
