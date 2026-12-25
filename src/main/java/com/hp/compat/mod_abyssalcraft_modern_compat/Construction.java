package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

final class Construction {
    private static final BlockSetType DARKSTONE_BUTTON = BlockSetType.register(new BlockSetType(
            "abyssalcraft_darkstone", true, true, true, BlockSetType.PressurePlateSensitivity.MOBS,
            SoundType.STONE, SoundEvents.IRON_DOOR_CLOSE, SoundEvents.IRON_DOOR_OPEN,
            SoundEvents.IRON_TRAPDOOR_CLOSE, SoundEvents.IRON_TRAPDOOR_OPEN,
            SoundEvents.STONE_PRESSURE_PLATE_CLICK_OFF, SoundEvents.STONE_PRESSURE_PLATE_CLICK_ON,
            SoundEvents.STONE_BUTTON_CLICK_OFF, SoundEvents.STONE_BUTTON_CLICK_ON));

    static Block create(String id, Catalog.Building spec) {
        MapColor color = switch (spec.color()) {
            case "COLOR_BLACK" -> MapColor.COLOR_BLACK;
            case "COLOR_RED" -> MapColor.COLOR_RED;
            case "COLOR_CYAN" -> MapColor.COLOR_CYAN;
            case "COLOR_PURPLE" -> MapColor.COLOR_PURPLE;
            case "COLOR_GREEN" -> MapColor.COLOR_GREEN;
            case "COLOR_BROWN" -> MapColor.COLOR_BROWN;
            case "WOOL" -> MapColor.WOOL;
            case "STONE" -> MapColor.STONE;
            default -> throw new IllegalArgumentException(spec.color());
        };
        var props = Block.Properties.of().mapColor(color).strength(spec.hardness(), spec.resistance());
        if (spec.wood()) props.sound(SoundType.WOOD).ignitedByLava();
        else props.sound(SoundType.STONE).requiresCorrectToolForDrops();
        return switch (spec.kind()) {
            case "brick" -> new Block(props);
            case "basic" -> new Planks(props);
            case "log" -> new Timber(props);
            case "light" -> new Block(props.lightLevel(state -> 15));
            case "pillar" -> new RotatedPillarBlock(props);
            case "monolith" -> new Block(props.noOcclusion()) {
                private static final net.minecraft.world.phys.shapes.VoxelShape POST = box(4, 0, 4, 12, 16, 12);
                @Override public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                        net.minecraft.world.phys.shapes.CollisionContext context) { return POST; }
            };
            case "stairs" -> spec.wood() ? new WoodStairs(props, spec.base()) :
                    new StairBlock(Materials.blocks.get(spec.base()).get().defaultBlockState(), props);
            case "singleslab" -> spec.wood() ? new WoodSlab(props) : new SlabBlock(props);
            case "wall" -> new WallBlock(props);
            case "fence" -> spec.wood() ? new WoodFence(props) : new FenceBlock(props);
            case "door" -> new DoorBlock(BlockSetType.DARK_OAK, props.noOcclusion().pushReaction(PushReaction.DESTROY));
            case "button" -> {
                boolean arrows = id.equals("dsbutton") || id.equals("dltbutton");
                BlockSetType set = id.equals("dltbutton") ? BlockSetType.DARK_OAK
                        : id.equals("dsbutton") ? DARKSTONE_BUTTON : BlockSetType.STONE;
                yield new ButtonBlock(set, arrows ? 30 : 20, props.noCollission().pushReaction(PushReaction.DESTROY));
            }
            case "pressureplate" -> new PressurePlateBlock(spec.wood() ? BlockSetType.DARK_OAK : BlockSetType.STONE,
                    props.noCollission().forceSolidOn().pushReaction(PushReaction.DESTROY));
            default -> throw new IllegalArgumentException("Unsupported block: " + id);
        };
    }

    private static final class Planks extends Block {
        Planks(Properties props) { super(props); }
        @Override public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
            return 20;
        }
        @Override public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
            return 5;
        }
    }

    static final BooleanProperty BARK = BooleanProperty.create("bark");
    private static final class Timber extends RotatedPillarBlock {
        Timber(Properties props) {
            super(props);
            registerDefaultState(defaultBlockState().setValue(BARK, false));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(BARK);
        }
        @Override public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
            return 5;
        }
        @Override public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
            return 5;
        }
    }

    private static final class WoodStairs extends StairBlock {
        WoodStairs(Properties props, String base) { super(Materials.blocks.get(base).get().defaultBlockState(), props); }
        @Override public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
            return 20;
        }
        @Override public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
            return 5;
        }
    }

    private static final class WoodSlab extends SlabBlock {
        WoodSlab(Properties props) { super(props); }
        @Override public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
            return 20;
        }
        @Override public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
            return 5;
        }
    }

    private static final class WoodFence extends FenceBlock {
        WoodFence(Properties props) { super(props); }
        @Override public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
            return 20;
        }
        @Override public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
            return 5;
        }
    }
}
