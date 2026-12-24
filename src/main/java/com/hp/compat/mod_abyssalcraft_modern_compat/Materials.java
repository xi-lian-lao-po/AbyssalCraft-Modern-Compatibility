package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.ForgeTier;
import net.minecraftforge.common.TierSortingRegistry;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

final class Materials {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Catalog.NS);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Catalog.NS);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Catalog.NS);
    static final Map<String, RegistryObject<Block>> blocks = new LinkedHashMap<>();
    static final Map<String, RegistryObject<Item>> items = new LinkedHashMap<>();
    private static final Map<String, Tier> tiers = new LinkedHashMap<>();
    private static final TagKey<Block> FAST = tag("ethaxium_fast_mining");

    private static TagKey<Block> tag(String name) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Catalog.NS, name));
    }

    static void register(IEventBus bus) {
        // 同级工具共享采掘门槛，避免将原 4 级材料排在下界合金之后。
        Tier dark = tier("darkstone", "darkstone_cobble", 1, 180, 5, 1, 5, Tiers.STONE, Tiers.IRON);
        Tier abyss = tier("abyssalnite", "abyingot", 4, 1261, 10, 4, 12, Tiers.NETHERITE, null);
        Tier coral = tier("coralium", "cingot", 5, 1800, 12, 5, 13, abyss, null);
        Tier dread = tier("dreadium", "dreadiumingot", 6, 2300, 14, 6, 14, coral, null);
        Tier eth = tier("ethaxium", "ethaxiumingot", 8, 2800, 16, 8, 20, dread, null);
        tiers.put("dpick", dark);
        tiers.put("apick", abyss);
        tiers.put("corpick", coral);
        tiers.put("dreadiumpickaxe", dread);
        tiers.put("ethaxiumpickaxe", eth);
        for (String id : Catalog.BLOCKS) blocks.put(id, BLOCKS.register(id, () -> mineral(id)));
        for (String id : Catalog.ITEMS) items.put(id, ITEMS.register(id, () -> item(id)));
        tab("acblocks", "darkstone");
        tab("acitems", "abyingot");
        tab("actools", "apick");
        tab("accrystals", "crystal_coralium");
        tab("acctools", "asword");
        tab("acfood", "antibeef");
        tab("accoins", "coin");
        tab("acdblocks", "monolithpillar");
        tab("acspells", "scroll_greater");
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
    }

    private static Tier tier(String name, String repair, int level, int uses, float speed, float damage,
                             int enchant, Tier after, Tier before) {
        var tool = new ForgeTier(level, uses, speed, damage, enchant, tag("needs_" + name + "_tool"),
                () -> Ingredient.of(items.get(repair).get()));
        return TierSortingRegistry.registerTier(tool, ResourceLocation.fromNamespaceAndPath(Catalog.NS, name),
                List.of(after), before == null ? List.of() : List.of(before));
    }

    private static String group(String id) {
        if (id.equals("multiblock") || id.equals("ritualaltar") || id.equals("ritualpedestal") || Catalog.FLAMES.contains(id) || id.equals("engraver_on") || Catalog.ENCOUNTERS.contains(id) && !id.equals("shoggothbiomass")) return "";
        if (id.startsWith("scroll_")) return "acspells";
        if (Catalog.CRYSTALS.containsKey(id)) return "accrystals";
        if (id.startsWith("dreadaltar") || id.equals("spirit_altar") || id.equals("materializer") || id.equals("solidlava") || Catalog.GHOUL_HEADS.contains(id) || id.equals("psdl") || id.equals("energydepositioner") || Catalog.POWER.containsKey(id) || Catalog.PLANTS.contains(id) || id.equals("statetransformer") || Catalog.decorativeStatue(id) || Catalog.activeStatue(id) || id.equals("monolithpillar") || id.equals("crate") || id.equals("engraver") || id.equals("crystallizer") || id.equals("transmutator")) return "acdblocks";
        if (Catalog.BLOCKS.contains(id)) return "acblocks";
        if (GatewayRoute.KEYS.contains(id) || tiers.containsKey(id)) return "actools";
        return Equipment.group(id);
    }
    private static void tab(String tab, String icon) {
        TABS.register(tab, () -> CreativeModeTab.builder().title(Component.translatable("itemGroup." + tab))
                .icon(() -> items.get(icon).get().getDefaultInstance()).displayItems((parameters, out) ->
                        items.forEach((name, entry) -> {
                            if (!tab.equals(group(name)) || !ModuleOption.visible(name)) return;
                            out.accept(entry.get());
                            if (entry.get() instanceof EnergyBlock.Portable portable) out.accept(portable.full());
                            if (entry.get() instanceof Tome tome) out.accept(tome.full());
                            if (entry.get() instanceof Scroll scroll && scroll.quality >= 3)
                                for (var spell : Scroll.Spell.ALL) if (spell.enabled()) out.accept(spell.write(new ItemStack(scroll)));
                            if (entry.get() instanceof GatekeeperStaff staff) out.accept(staff.rendingStack());
                            if (entry.get() instanceof DimensionalCage cage) out.accept(cage.full());
                            if (entry.get() instanceof StoneTablet tablet) {
                                out.accept(tablet.example(false));
                                out.accept(tablet.example(true));
                            }
                        })).build());
    }

    private static Block mineral(String id) {
        if (AbyssalFluids.family(id) != null) return new AbyssalFluids.Pool(AbyssalFluids.family(id));
        if (id.equals("shoggothblock")) return new ShoggothOoze();
        if (id.equals("energydepositioner")) return new Depositioner();
        if (Catalog.POWER.containsKey(id)) return EnergyBlock.create(Catalog.POWER.get(id));
        if (Catalog.PLANTS.contains(id) || Catalog.SOILS.contains(id)) return Vegetation.create(id);
        if (Catalog.CRYSTALS.containsKey(id)) return new Cluster();
        if (id.equals("fire")) return new MimicFire();
        if (id.equals("ritualaltar") || id.equals("ritualpedestal")) return new RitualBlock(id.equals("ritualaltar"));
        if (id.equals("multiblock")) return new PowerSite();
        if (Catalog.FLAMES.contains(id)) return new GatewayFlame(Catalog.FLAMES.indexOf(id));
        if (GatewayRoute.PORTALS.contains(id)) return new Gateway(GatewayRoute.PORTALS.indexOf(id));
        if (id.equals("psdl")) return new Powerstone();
        if (id.equals("solidlava")) return new SolidLava();
        if (id.startsWith("dreadaltar")) return new DreadAltar(id.equals("dreadaltartop"));
        if (id.equals("spirit_altar")) return new SpiritAltar();
        if (id.equals("materializer")) return new Materializer();
        if (id.equals("abyssalsandglass")) return new GlassBlock(Block.Properties.copy(Blocks.GLASS));
        if (id.equals("calcifiedstone")) return new Block(Block.Properties.of().mapColor(MapColor.COLOR_GRAY)
                .strength(12, 30).requiresCorrectToolForDrops());
        if (id.equals("odbcore") || id.equals("odb")) return new OblivionCore(id.equals("odb"));
        if (id.equals("crate")) return new Storage.Crate();
        if (id.equals("engraver_on")) return new HouseTrigger();
        if (Catalog.GHOUL_HEADS.contains(id)) return new GhoulHead(Catalog.GHOUL_HEADS.indexOf(id));
        if (Catalog.ENCOUNTERS.contains(id)) return new EncounterBlock(id);
        if (id.equals("engraver")) return new Engraver();
        if (Catalog.activeStatue(id)) return new Statue(id);
        if (Catalog.decorativeStatue(id)) return new DecorativeStatue();
        if (id.equals("statetransformer")) return new StateTransformer();
        if (id.equals("crystallizer") || id.equals("transmutator")) return new ProcessingFurnace(id.equals("transmutator"));
        var building = Catalog.BUILDINGS.get(id);
        if (building != null) return Construction.create(id, building);
        var data = Catalog.ROCKS.get(id);
        MapColor color = switch (data.color()) {
            case "COLOR_GREEN" -> MapColor.COLOR_GREEN;
            case "COLOR_RED" -> MapColor.COLOR_RED;
            case "COLOR_BLACK" -> MapColor.COLOR_BLACK;
            case "COLOR_PURPLE" -> MapColor.COLOR_PURPLE;
            case "COLOR_CYAN" -> MapColor.COLOR_CYAN;
            case "WOOL" -> MapColor.WOOL;
            case "STONE" -> MapColor.STONE;
            default -> throw new IllegalArgumentException(data.color());
        };
        var props = Block.Properties.of().mapColor(color).strength(data.strength(), data.resistance())
                .sound(data.metal() ? SoundType.METAL : SoundType.STONE).requiresCorrectToolForDrops();
        return switch (id) {
            case "coraliumore", "abycorore", "nitreore", "abynitore" -> new DropExperienceBlock(props, UniformInt.of(0, 2));
            case "coraliumstone", "abypcorore" -> new DropExperienceBlock(props, UniformInt.of(2, 5));
            case "abydiaore" -> new DropExperienceBlock(props, UniformInt.of(3, 7));
            case "ethaxium", "ethaxiumblock", "omotholstone" -> new Block(props) {
                @Override public boolean canEntityDestroy(BlockState state, BlockGetter world, BlockPos pos, Entity entity) {
                    if (entity instanceof EnderDragon) return false;
                    if (entity instanceof WitherBoss || entity instanceof WitherSkull) return id.equals("omotholstone");
                    return super.canEntityDestroy(state, world, pos, entity);
                }
            };
            default -> new Block(props);
        };
    }

    private static final class Cluster extends Block {
        private static final VoxelShape SHAPE = box(3.2, 0, 3.2, 12.8, 11.2, 12.8);
        Cluster() {
            super(Properties.of().mapColor(MapColor.STONE).strength(4f, 1.6f).sound(SoundType.GLASS)
                    .requiresCorrectToolForDrops().noOcclusion());
        }
        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }
    }

    private static Component title(String id, Component original) {
        ChatFormatting color = switch (id) {
            case "odb", "odbcore", "dreadshard", "dreadchunk", "dreadiumingot", "dreadfragment", "dreadiumpickaxe", "dreadiumblock" -> ChatFormatting.DARK_RED;
            case "abyingot", "apick", "abyblock" -> ChatFormatting.DARK_AQUA;
            case "cpearl", "cingot", "ethaxiumingot", "corpick", "ethaxiumpickaxe", "ethaxiumblock", "corblock" -> ChatFormatting.AQUA;
            default -> null;
        };
        return color == null ? original : original.copy().withStyle(color);
    }
    private static void details(String id, List<Component> lines) {
        if (id.equals("odb")) lines.add(Component.translatable("tooltip.odb"));
        if (Catalog.decorativeStatue(id)) lines.add(Component.translatable("tooltip.decorativestatue"));
        var crystal = Catalog.CRYSTALS.get(id);
        if (crystal != null) lines.add(Component.translatable("tooltip.abyssalcraft.crystal").append(": " + crystal.formula()));
        if (id.startsWith("ccluster")) lines.add(Component.translatable("tooltip.abyssalcraft.gems", id.substring(8)));
    }
    private static Item item(String id) {
        if (AbyssalFluids.family(id) != null) return AbyssalFluids.family(id).bucket();
        if (id.contains("charm_")) return new Charm(id);
        if (Catalog.POWER.containsKey(id)) return new EnergyBlock.Portable((EnergyBlock)blocks.get(id).get());
        if (GatewayRoute.KEYS.contains(id)) return new GatewayKey(GatewayRoute.KEYS.indexOf(id));
        if (id.equals("powerstonetracker")) return new PowerstoneTracker();
        if (Scroll.TYPES.contains(id)) return new Scroll(id);
        if (Tome.BOOKS.contains(id)) return new Tome(Tome.BOOKS.indexOf(id));
        if (id.equals("stonetablet")) return new StoneTablet();
        if (id.startsWith("drainstaff")) return new RendingStaff(switch (id) {
            case "drainstaff" -> 1;
            case "drainstaff_aw" -> 2;
            case "drainstaff_dl" -> 3;
            case "drainstaff_omt" -> 4;
            default -> throw new IllegalArgumentException(id);
        });
        if (id.startsWith("crystalbag_")) return new CrystalBag(id);
        Item gear = Equipment.create(id, tiers);
        if (gear != null) return gear;
        if (id.equals("door_dlt") || id.equals("door_drt"))
            return new DoubleHighBlockItem(blocks.get(id).get(), new Item.Properties());
        if (blocks.containsKey(id)) return new BlockItem(blocks.get(id).get(), new Item.Properties()) {
            @Override public Component getName(ItemStack stack) { return title(id, super.getName(stack)); }
            @Override public void appendHoverText(ItemStack stack, Level world, List<Component> lines, TooltipFlag flag) {
                super.appendHoverText(stack, world, lines, flag);
                details(id, lines);
            }
        };
        if (tiers.containsKey(id)) return new PickaxeItem(tiers.get(id), 1, -2.8F, new Item.Properties()) {
            @Override public Component getName(ItemStack stack) { return title(id, super.getName(stack)); }
            @Override public float getDestroySpeed(ItemStack stack, BlockState state) {
                if (id.equals("ethaxiumpickaxe") && state.is(FAST)) return 10 * getTier().getSpeed();
                return super.getDestroySpeed(stack, state);
            }
        };
        return new Item(new Item.Properties().stacksTo(id.startsWith("ccluster") ? 16 : 64)) {
            @Override public Component getName(ItemStack stack) { return title(id, super.getName(stack)); }
            @Override public int getBurnTime(ItemStack stack, RecipeType<?> type) {
                return switch (id) {
                    case "methane" -> 10000;
                    case "charcoal" -> 1600;
                    default -> super.getBurnTime(stack, type);
                };
            }
            @Override public void appendHoverText(ItemStack stack, Level world, List<Component> lines, TooltipFlag flag) {
                details(id, lines);
            }
        };
    }
}
