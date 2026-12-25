package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

final class MonolithGoal extends Goal {
    private static volatile StructureData.Template layer;
    private final Shoggoth leader;
    private final List<Shoggoth> helpers = new ArrayList<>(3);
    private BlockPos site;
    private int time;
    MonolithGoal(Shoggoth leader) {
        this.leader = leader;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    // 只接受原生成器中以局部坐标加减一构成的柱身截面。
    static void initialize(byte[] bytes) {
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        if (!node.name.equals("com/shinoow/abyssalcraft/common/world/gen/WorldGenShoggothMonolith"))
            throw new IllegalArgumentException(node.name);
        var data = new StructureData();
        int count = 0;
        for (var method : node.methods) for (var op : method.instructions) {
            if (!(op instanceof FieldInsnNode field) || field.getOpcode() != GETSTATIC || !field.name.equals("stone")
                    || !field.owner.equals("com/shinoow/abyssalcraft/api/block/ACBlocks")) continue;
            if (!(op.getNext() instanceof IntInsnNode meta) || meta.operand != 7
                    || !(op.getPrevious() instanceof MethodInsnNode ctor) || !ctor.owner.equals("net/minecraft/util/math/BlockPos")
                    || !ctor.desc.equals("(III)V")) throw invalid();
            var z = ctor.getPrevious();
            int dz = offset(z);
            var h = local(z, dz, 6).getPrevious();
            if (h.getOpcode() != IADD) throw invalid();
            var x = local(local(h.getPrevious(), 0, 8).getPrevious(), 0, 5).getPrevious();
            int dx = offset(x);
            local(x, dx, 4);
            data.put(dx, 0, dz, new StructureData.State("abyssalcraft:monolithstone"));
            count++;
        }
        var parsed = data.build();
        if (count != 9 || parsed.positions().size() != 9) throw invalid();
        layer = parsed;
    }
    private static int offset(AbstractInsnNode op) {
        if (op.getOpcode() == ILOAD) return 0;
        if (op.getPrevious().getOpcode() != ICONST_1) throw invalid();
        return switch (op.getOpcode()) { case IADD -> 1; case ISUB -> -1; default -> throw invalid(); };
    }
    private static AbstractInsnNode local(AbstractInsnNode op, int offset, int expected) {
        if (offset != 0) op = op.getPrevious().getPrevious();
        if (!(op instanceof VarInsnNode v) || op.getOpcode() != ILOAD || v.var != expected) throw invalid();
        return op;
    }
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("Invalid monolith layout"); }
    @Override public boolean canUse() {
        int cooldown = Shoggoth.cooldown.get();
        if (cooldown == 0 || leader.isBaby() || leader.assisting || leader.building || leader.timer < cooldown
                || !EventHooks.canEntityGrief(leader.level(), leader)) return false;
        var nearby = leader.level().getEntitiesOfClass(Shoggoth.class, leader.getBoundingBox().inflate(16),
                s -> s != leader && s.isAlive() && !s.assisting && !s.building);
        if (nearby.size() < 3 || (site = locate()) == null) return false;
        for (var other : nearby) {
            if (other.distanceToSqr(leader) > 144) continue;
            other.timer = Math.max(0, other.timer - 200);
            other.assisting = true;
            helpers.add(other);
            if (helpers.size() == 3) {
                leader.building = true;
                return true;
            }
        }
        stop();
        return false;
    }
    private BlockPos locate() {
        var rng = leader.getRandom();
        var world = leader.level();
        for (int i = 0; i < 10; i++) {
            var pos = leader.blockPosition().offset(rng.nextInt(20) - 10, rng.nextInt(6) - 3, rng.nextInt(20) - 10);
            if (!world.hasChunksAt(pos.offset(-1,-1,-1), pos.offset(1,1,1)) || !world.isEmptyBlock(pos.above())
                    || !world.getBlockState(pos).canBeReplaced()) continue;
            var base = world.getBlockState(pos.below());
            if (base.is(Vegetation.block("monolithstone")) || base.is(Vegetation.block("shoggothbiomass"))
                    || !base.isFaceSturdy(world, pos.below(), Direction.UP)) continue;
            for (var probe : BlockPos.betweenClosed(pos.offset(-1,-1,-1), pos.offset(1,1,1)))
                if (world.getBlockState(probe).getBlock() instanceof ShoggothOoze) return probe.immutable();
            return pos;
        }
        return null;
    }
    @Override public boolean canContinueToUse() {
        return leader.building && time >= 0 && helpers.stream().allMatch(s -> s.isAlive() && s.level() == leader.level());
    }
    @Override public boolean isInterruptable() { return false; }
    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void start() {
        time = 400;
        var rng = leader.getRandom();
        leader.getNavigation().moveTo(site.getX() + (rng.nextBoolean() ? 3 : -3), site.getY(),
                site.getZ() + (rng.nextBoolean() ? 3 : -3), .38);
        for (var helper : helpers) helper.getNavigation().moveTo(leader, .38);
    }
    @Override public void tick() {
        time--;
        if (!(leader.level() instanceof ServerLevel world) || leader.distanceToSqr(site.getX(), site.getY(), site.getZ()) > 64
                || helpers.stream().anyMatch(s -> s.distanceToSqr(leader) > 64)) return;
        leader.timer = 0;
        for (var other : world.getEntitiesOfClass(Shoggoth.class, leader.getBoundingBox().inflate(32))) {
            if (other.distanceToSqr(site.getX(), site.getY(), site.getZ()) > 25) continue;
            var rng = other.getRandom();
            other.getNavigation().moveTo(site.getX() + (rng.nextBoolean() ? 7 : -7), other.getY(),
                    site.getZ() + (rng.nextBoolean() ? 7 : -7), .7);
        }
        if (world.hasChunkAt(site)) build(world);
        leader.building = false;
    }
    @Override public void stop() {
        for (var helper : helpers) helper.assisting = false;
        helpers.clear();
        leader.building = false;
        site = null;
    }
    private void build(ServerLevel world) {
        var at = site;
        if (world.getBlockState(at.below()).getBlock() instanceof ShoggothOoze) at = at.below();
        while (world.isEmptyBlock(at) && at.getY() > 2) at = at.below();
        if (world.isEmptyBlock(at) || !world.getBlockState(at.below()).isFaceSturdy(world, at.below(), Direction.UP)) return;
        var rng = leader.getRandom();
        int height = rng.nextInt(8) + 5;
        var data = layer;
        for (int y = 0; y <= height; y++) for (var offset : data.positions()) {
            if (y == height && (offset.x() != 0 || offset.z() != 0)) continue;
            var pos = at.offset(offset.x(), y, offset.z());
            if (!world.hasChunkAt(pos) || !world.isInWorldBounds(pos) || !world.getWorldBorder().isWithinBounds(pos)) return;
            var state = world.getBlockState(pos);
            if (state.hasBlockEntity() || state.getDestroySpeed(world, pos) < 0
                    || !state.isAir() && !CommonHooks.canEntityDestroy(world, pos, leader)) return;
        }
        var slice = new StructureTemplate();
        slice.load(world.registryAccess().registryOrThrow(Registries.BLOCK).asLookup(), data.data());
        var settings = new StructurePlaceSettings().setIgnoreEntities(true).setLiquidSettings(net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings.IGNORE_WATERLOGGING);
        var origin = at.offset(data.min().x(), 0, data.min().z());
        for (int y = 0; y < height; y++) {
            var start = origin.above(y);
            if (!slice.placeInWorld(world, start, start, settings, world.random, 2)) return;
        }
        world.setBlock(at, Vegetation.block("shoggothbiomass").defaultBlockState(), 2);
        String id = Catalog.LEGACY.get("statue/" + rng.nextInt(7));
        var facing = Direction.from2DDataValue(rng.nextInt(3));
        world.setBlock(at.above(height), Vegetation.block(id).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing), 2);
        world.playSound(null, at.getX(), at.getY(), at.getZ(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 2, world.random.nextFloat() * .1F * .9F);
    }
}
