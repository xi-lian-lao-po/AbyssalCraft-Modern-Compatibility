package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.hp.compat.mod_abyssalcraft_modern_compat.loader.OriginalArchive;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class HouseTrigger extends Block {
    private static final VoxelShape SHAPE = box(3.2, 0, 3.2, 12.8, 12.8, 12.8);
    private static volatile HouseReader.Houses houses;

    static void initialize(OriginalArchive.HouseData input) {
        houses = HouseReader.parse(input);
        MonolithGoal.initialize(input.monolith());
        MineTemplates.initialize(input.mines());
        StrongholdTemplates.initialize(input.strongholds());
        DarklandsLayouts.initialize(input.ruins());
        WastelandRuins.initialize(input.ruins());
        SitePreview.initialize(input.sites());
    }

    HouseTrigger() { super(Properties.of().strength(1F, Float.MAX_VALUE).sound(SoundType.WOOD).noOcclusion()); }

    @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (!(level instanceof ServerLevel world)) return InteractionResult.SUCCESS;
        if (!world.mayInteract(player, pos) || !player.mayUseItemAt(pos, hit.getDirection(), player.getMainHandItem()))
            return InteractionResult.FAIL;
        boolean large = Afflictions.coralPlayer(player);
        if (!large && world.random.nextFloat() > 0.1F) {
            player.displayClientMessage(Component.translatable("house.abyssalcraft.aborted"), false);
            world.removeBlock(pos, false);
            return InteractionResult.CONSUME;
        }
        boolean inverse = !large && world.random.nextBoolean();
        var parts = houses;
        var part = large ? (ModuleOption.enabled("ethaxium_brick_stairs") ? parts.full() : parts.plain())
                : inverse ? parts.inverted() : parts.cottage();
        for (var cell : part.positions()) {
            var target = pos.offset(cell.x(), cell.y(), cell.z());
            if (!world.isInWorldBounds(target) || !world.getWorldBorder().isWithinBounds(target) || !world.hasChunkAt(target)
                    || !world.mayInteract(player, target) || !player.mayUseItemAt(target, hit.getDirection(), player.getMainHandItem())
                    || world.getBlockState(target).hasBlockEntity() || world.getBlockState(target).getDestroySpeed(world, target) < 0) {
                player.displayClientMessage(Component.translatable("house.abyssalcraft.blocked"), false);
                return InteractionResult.FAIL;
            }
        }
        var template = new StructureTemplate();
        template.load(world.registryAccess().registryOrThrow(Registries.BLOCK).asLookup(), part.data());
        var min = part.min();
        var origin = pos.offset(min.x(), min.y(), min.z());
        var settings = new StructurePlaceSettings().setIgnoreEntities(true).setLiquidSettings(net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings.IGNORE_WATERLOGGING);
        if (!template.placeInWorld(world, origin, origin, settings, world.random, UPDATE_CLIENTS)) return InteractionResult.FAIL;
        if (!large) {
            world.removeBlock(pos, false);
            player.displayClientMessage(Component.translatable("house.abyssalcraft." + (inverse ? "inverted" : "small")), false);
        }
        return InteractionResult.CONSUME;
    }
}
