package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.google.gson.JsonObject;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

final class Storage {
    private static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, Catalog.NS);
    static final RegistryObject<net.minecraft.core.particles.SimpleParticleType> CORAL_DUST = PARTICLES.register("coral_dust",
            () -> new net.minecraft.core.particles.SimpleParticleType(false));
    static final RegistryObject<net.minecraft.core.particles.SimpleParticleType> STREAM = PARTICLES.register("pe_stream",
            () -> new net.minecraft.core.particles.SimpleParticleType(false));
    static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, Catalog.NS);
    static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, Catalog.NS);
    static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, Catalog.NS);
    static final RegistryObject<BlockEntityType<SpiritAltar.Controller>> SPIRIT_ALTAR = TILES.register("spirit_altar",
            () -> BlockEntityType.Builder.of(SpiritAltar.Controller::new, Materials.blocks.get("spirit_altar").get()).build(null));
    static final RegistryObject<MenuType<SpiritMenu>> FILTER = MENUS.register("configurator",
            () -> IForgeMenuType.create(SpiritMenu::new));
    static final RegistryObject<net.minecraft.core.particles.SimpleParticleType> VOID_DUST = PARTICLES.register("void_dust",
            () -> new net.minecraft.core.particles.SimpleParticleType(false));
    static final RegistryObject<net.minecraft.core.particles.SimpleParticleType> BLUE_FLAME = PARTICLES.register("blue_flame",
            () -> new net.minecraft.core.particles.SimpleParticleType(false));
    static final RegistryObject<BlockEntityType<Materializer.Machine>> MATERIALIZER = TILES.register("materializer",
            () -> BlockEntityType.Builder.of(Materializer.Machine::new, Materials.blocks.get("materializer").get()).build(null));
    static final RegistryObject<MenuType<MatterMenu>> MATERIALIZING = MENUS.register("materializer",
            () -> new MenuType<>((id, inventory) -> new MatterMenu(id, inventory, new SimpleContainer(2)),
                    net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    static final RegistryObject<BlockEntityType<Box>> BOX = TILES.register("crate",
            () -> BlockEntityType.Builder.of(Box::new, Materials.blocks.get("crate").get()).build(null));
    static final RegistryObject<MenuType<CrystalBag.Menu>> BAG = MENUS.register("crystalbag",
            () -> IForgeMenuType.create(CrystalBag.Menu::new));
    static final RegistryObject<RecipeSerializer<FluidCrafting>> FLUID_CRAFTING = SERIALIZERS.register("fluid_crafting", FluidCrafting.Codec::new);
    static final RegistryObject<RecipeSerializer<Upgrade>> UPGRADE = SERIALIZERS.register("bag_upgrade", UpgradeCodec::new);

    static final RegistryObject<BlockEntityType<Engraver.Machine>> ENGRAVER = TILES.register("engraver",
            () -> BlockEntityType.Builder.of(Engraver.Machine::new, Materials.blocks.get("engraver").get()).build(null));
    static final RegistryObject<MenuType<EngraverMenu>> ENGRAVING = MENUS.register("engraver",
            () -> new MenuType<>((id, inventory) -> new EngraverMenu(id, inventory, new SimpleContainer(3), DataSlot.standalone()), net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));

    static final RegistryObject<BlockEntityType<ProcessingFurnace.Machine>> CRYSTALLIZER = TILES.register("crystallizer",
            () -> BlockEntityType.Builder.of(ProcessingFurnace.Machine::new, Materials.blocks.get("crystallizer").get()).build(null));
    static final RegistryObject<MenuType<ProcessingMenu>> CRYSTALLIZING = MENUS.register("crystallizer",
            () -> new MenuType<>((id, inventory) -> new ProcessingMenu(id, inventory, new SimpleContainer(4), new SimpleContainerData(3)),
                    net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    static final RegistryObject<BlockEntityType<ProcessingFurnace.Machine>> TRANSMUTATOR = TILES.register("transmutator",
            () -> BlockEntityType.Builder.of(ProcessingFurnace.Machine::new, Materials.blocks.get("transmutator").get()).build(null));
    static final RegistryObject<MenuType<ProcessingMenu>> TRANSMUTING = MENUS.register("transmutator",
            () -> new MenuType<>((id, inventory) -> new ProcessingMenu(id, inventory, new SimpleContainer(3), new SimpleContainerData(3)),
                    net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));

    static final RegistryObject<BlockEntityType<StateTransformer.Machine>> TRANSFORMER = TILES.register("statetransformer",
            () -> BlockEntityType.Builder.of(StateTransformer.Machine::new, Materials.blocks.get("statetransformer").get()).build(null));
    static final RegistryObject<MenuType<TransformerMenu>> TRANSFORMING = MENUS.register("statetransformer",
            () -> new MenuType<>((id, inventory) -> new TransformerMenu(id, inventory, new SimpleContainer(50), new SimpleContainerData(2)),
                    net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));

    static final RegistryObject<BlockEntityType<RitualNode>> RITUAL = TILES.register("ritual_node",
            () -> BlockEntityType.Builder.of(RitualNode::new, Materials.blocks.get("ritualaltar").get(),
                    Materials.blocks.get("ritualpedestal").get()).build(null));
    static final RegistryObject<BlockEntityType<EnergyNode>> ENERGY = TILES.register("energy_node",
            () -> BlockEntityType.Builder.of(EnergyNode::new,
                    Catalog.POWER.keySet().stream().map(id -> Materials.blocks.get(id).get()).toArray(Block[]::new)).build(null));
    static final RegistryObject<MenuType<EnergyMenu>> ENERGY_MENU = MENUS.register("energycontainer",
            () -> new MenuType<>((id, inventory) -> new EnergyMenu(id, inventory, new SimpleContainer(2), new SimpleContainerData(4)),
                    net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));

    static final RegistryObject<MenuType<EnergyMenu>> RENDING_MENU = MENUS.register("rendingpedestal",
            () -> new MenuType<>((id, inventory) -> new EnergyMenu(id, inventory, new SimpleContainer(6), new SimpleContainerData(12)),
                    net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));

    static final RegistryObject<BlockEntityType<GhoulHead.Tile>> GHOUL_HEAD = TILES.register("ghoul_head",
            () -> BlockEntityType.Builder.of(GhoulHead.Tile::new, Catalog.GHOUL_HEADS.stream()
                    .map(Vegetation::block).toArray(Block[]::new)).build(null));
    static final RegistryObject<BlockEntityType<EncounterBlock.Trigger>> ENCOUNTER = TILES.register("encounter",
            () -> BlockEntityType.Builder.of(EncounterBlock.Trigger::new, Catalog.ENCOUNTERS.stream()
                    .map(Vegetation::block).toArray(Block[]::new)).build(null));
    static final RegistryObject<BlockEntityType<PowerSite.Base>> SITE = TILES.register("multiblock",
            () -> BlockEntityType.Builder.of(PowerSite.Base::new, Materials.blocks.get("multiblock").get()).build(null));
    static final RegistryObject<BlockEntityType<Statue.Source>> STATUE = TILES.register("statue",
            () -> BlockEntityType.Builder.of(Statue.Source::new, Catalog.BLOCKS.stream().filter(Catalog::activeStatue)
                    .map(id -> Materials.blocks.get(id).get()).toArray(Block[]::new)).build(null));
    static final RegistryObject<BlockEntityType<Depositioner.Machine>> DEPOSITIONER = TILES.register("energydepositioner",
            () -> BlockEntityType.Builder.of(Depositioner.Machine::new, Materials.blocks.get("energydepositioner").get()).build(null));
    static final RegistryObject<MenuType<DepositionMenu>> DEPOSITION = MENUS.register("energydepositioner",
            () -> new MenuType<>((id, inventory) -> new DepositionMenu(id, inventory, new SimpleContainer(2), new SimpleContainerData(2)),
                    net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));

    static final RegistryObject<MenuType<SpellMenu>> INSCRIBE = MENUS.register("spellbook", () -> IForgeMenuType.create(SpellMenu::new));
    static final RegistryObject<MenuType<Tome.Reader>> TOME = MENUS.register("necronomicon",
            () -> IForgeMenuType.create(Tome.Reader::new));

    static void register(IEventBus bus) {
        bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            Engraver.prepare();
            CrystalRecipes.prepare();
            Transmutation.prepare();
            MatterRecipes.prepare();
        }));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CrystalRecipes::classicFuel);
        PARTICLES.register(bus);
        TILES.register(bus);
        MENUS.register(bus);
        SERIALIZERS.register(bus);
    }

    static final class Crate extends BaseEntityBlock {
        Crate() { super(Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(3, 6)); }
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Box(pos, state); }
        @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
        @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                                 InteractionHand hand, BlockHitResult hit) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof Box box) player.openMenu(box);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity owner, ItemStack stack) {
            if (stack.hasCustomHoverName() && level.getBlockEntity(pos) instanceof Box box) box.setCustomName(stack.getHoverName());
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
        @Override public void load(CompoundTag tag) {
            super.load(tag);
            items = NonNullList.withSize(36, ItemStack.EMPTY);
            if (!tryLoadLootTable(tag)) ContainerHelper.loadAllItems(tag, items);
        }
        @Override protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            if (!trySaveLootTable(tag)) ContainerHelper.saveAllItems(tag, items);
        }
        @Override protected AbstractContainerMenu createMenu(int window, Inventory inventory) {
            return new ChestMenu(MenuType.GENERIC_9x4, window, inventory, this, 4);
        }
    }

    // 在合成结果生成时拷贝，而非事后改写玩家背包，保证连续合成和自动合成使用同一份结果。
    static final RegistryObject<RecipeSerializer<Upgrade>> TOME_UPGRADE = SERIALIZERS.register("tome_upgrade", UpgradeCodec::new);

    static final class Upgrade extends ShapedRecipe {
        Upgrade(ShapedRecipe recipe) {
            super(recipe.getId(), recipe.getGroup(), recipe.category(), recipe.getWidth(), recipe.getHeight(),
                    recipe.getIngredients(), recipe.getResultItem(RegistryAccess.EMPTY), recipe.showNotification());
        }
        @Override public RecipeSerializer<?> getSerializer() {
            return getResultItem(RegistryAccess.EMPTY).getItem() instanceof Tome ? TOME_UPGRADE.get() : UPGRADE.get();
        }
        @Override public ItemStack assemble(CraftingContainer grid, RegistryAccess registries) {
            var result = super.assemble(grid, registries);
            if (result.getCount() != 1) return ItemStack.EMPTY;
            if (result.getItem() instanceof Tome target) {
                boolean found = false;
                for (int i = 0; i < grid.getContainerSize(); i++) {
                    var book = grid.getItem(i);
                    if (!(book.getItem() instanceof Tome from)) continue;
                    if (found || from.tier + 1 != target.tier) return ItemStack.EMPTY;
                    found = true;
                    target.store(result, from.energy(book));
                    if (book.hasTag() && !book.getTag().getString("owner").isEmpty())
                        result.getOrCreateTag().putString("owner", book.getTag().getString("owner"));
                }
                return found ? result : ItemStack.EMPTY;
            }
            if (!(result.getItem() instanceof CrystalBag bag)) return ItemStack.EMPTY;
            ItemStack source = ItemStack.EMPTY;
            for (int i = 0; i < grid.getContainerSize(); i++) {
                var input = grid.getItem(i);
                if (!(input.getItem() instanceof CrystalBag from)) continue;
                if (!source.isEmpty() || from.capacity >= bag.capacity) return ItemStack.EMPTY;
                source = input;
            }
            if (source.isEmpty()) return ItemStack.EMPTY;
            result.getOrCreateTag().putInt("InvSize", bag.capacity);
            if (source.hasTag()) result.getOrCreateTag().put("ItemInventory", source.getTag().getList("ItemInventory", 10).copy());
            return result;
        }
    }

    static final class UpgradeCodec implements RecipeSerializer<Upgrade> {
        private final ShapedRecipe.Serializer vanilla = new ShapedRecipe.Serializer();
        @Override public Upgrade fromJson(ResourceLocation id, JsonObject json) { return new Upgrade(vanilla.fromJson(id, json)); }
        @Override public Upgrade fromNetwork(ResourceLocation id, FriendlyByteBuf buf) { return new Upgrade(vanilla.fromNetwork(id, buf)); }
        @Override public void toNetwork(FriendlyByteBuf buf, Upgrade recipe) { vanilla.toNetwork(buf, recipe); }
    }
}
