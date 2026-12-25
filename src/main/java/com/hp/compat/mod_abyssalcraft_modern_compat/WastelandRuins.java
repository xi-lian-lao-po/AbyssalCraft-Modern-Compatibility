package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;
import static com.hp.compat.mod_abyssalcraft_modern_compat.StructureData.*;

final class WastelandRuins {
    private static volatile Template ruin, link, last;
    private static final ResourceKey<LootTable> CORRIDOR = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(Catalog.NS, "chests/stronghold_corridor"));

    static void initialize(Map<String, byte[]> data) {
        var building = new StructureData();
        var nodes = HouseReader.method(HouseReader.fields(data.get("Abyruin"), "common/structures/abyss/Abyruin"), "func_180709_b");
        int air = 0;
        for (int i = 0; i < nodes.length; i++) {
            if (!(nodes[i] instanceof MethodInsnNode call) || !call.name.equals("func_180501_a")) continue;
            int p = i - 1;
            if (HouseReader.literal(nodes[p--]) != 2) throw invalid(i);
            String getter = ((MethodInsnNode)nodes[p--]).name;
            int meta = switch (getter) {
                case "func_176223_P" -> 0;
                case "func_176203_a" -> HouseReader.literal(nodes[p--]);
                default -> throw invalid(i);
            };
            var field = (FieldInsnNode)nodes[p--];
            State state = switch (field.name) {
                case "abyssal_stone_brick" -> new State("abyssalcraft:abybrick");
                case "abyssal_stone_brick_fence" -> new State("abyssalcraft:abyfence");
                case "stone" -> new State(meta == 1 ? "abyssalcraft:abystone" : "abyssalcraft:cstone");
                case "field_150350_a" -> { air++; yield new State("minecraft:air"); }
                case "field_150478_aa" -> new State("minecraft:torch");
                case "field_150468_ap" -> new State("minecraft:ladder", Map.of("facing","north"));
                case "field_150486_ae" -> new State("minecraft:chest", Map.of("facing",meta == 2 ? "north" : "south"));
                default -> throw invalid(i);
            };
            if (!(nodes[p--] instanceof MethodInsnNode init) || !init.name.equals("<init>") || !init.desc.equals("(III)V")) throw invalid(i);
            int[] xyz = new int[3];
            for (int axis = 2; axis >= 0; axis--) {
                int op = nodes[p].getOpcode();
                if (op == IADD || op == ISUB) {
                    xyz[axis] = HouseReader.literal(nodes[p-1]) * (op == IADD ? 1 : -1);
                    p -= 2;
                }
                if (!(nodes[p--] instanceof VarInsnNode v) || v.getOpcode() != ILOAD || v.var != 4 + axis) throw invalid(i);
            }
            building.put(xyz[0],xyz[1],xyz[2],state);
        }
        ruin = building.build();
        if (air != 228 || ruin.positions().size() != 563) throw invalid(air);

        // 只提取循环中相对链节起点的常量。最后一节额外封顶，不能在中间重复封顶。
        nodes = HouseReader.method(HouseReader.fields(data.get("Chains"), "common/structures/abyss/Chains"), "func_180709_b");
        var segment = new StructureData();
        State material = new State("abyssalcraft:coraliumcobblestone");
        int count = 0;
        for (int i = 0; i < nodes.length; i++) {
            if (!(nodes[i] instanceof MethodInsnNode call) || !call.name.equals("func_175903_a")
                    || !(nodes[i-1] instanceof VarInsnNode state) || state.var != 5) continue;
            var offset = (MethodInsnNode)nodes[i-2];
            boolean up = offset.name.equals("func_177981_b");
            if (!up && !offset.name.equals("func_177982_a")) throw invalid(i);
            int p = i - 3;
            int z = up ? 0 : HouseReader.literal(nodes[p--]);
            boolean plus = nodes[p].getOpcode() == IADD;
            if (plus) p--;
            if (nodes[p--].getOpcode() != IMUL || HouseReader.literal(nodes[p--]) != 6
                    || !(nodes[p--] instanceof VarInsnNode loop) || loop.var != 12) throw invalid(i);
            int y = plus ? HouseReader.literal(nodes[p--]) : 0;
            int x = up ? 0 : HouseReader.literal(nodes[p]);
            if (y == 6) link = segment.build();
            segment.put(x,y,z,material);
            count++;
        }
        last = segment.build();
        if (count != 11 || link == null || link.positions().size() != 10 || last.positions().size() != 11) throw invalid(count);
    }
    private static IllegalArgumentException invalid(int pos) {
        return new IllegalArgumentException("Unexpected wasteland layout at " + pos);
    }

    private static StructureTemplate read(WorldGenLevel world, Template part) {
        var result = new StructureTemplate();
        result.load(world.registryAccess().registryOrThrow(Registries.BLOCK).asLookup(), part.data());
        return result;
    }
    private static boolean place(WorldGenLevel world, BlockPos center, Template part, StructureTemplate template, RandomSource rng) {
        var min = part.min();
        var at = center.offset(min.x(), min.y(), min.z());
        var settings = new StructurePlaceSettings().setIgnoreEntities(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        return template.placeInWorld(world, at, at, settings, rng, 2);
    }

    static boolean small(WorldGenLevel world, BlockPos point, RandomSource rng) {
        var ground = world.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, point);
        if (rng.nextInt(200) != 0) return false;
        while (ground.getY() > 2 && world.isEmptyBlock(ground)) ground = ground.below();
        var floor = world.getBlockState(ground);
        if (ground.getY() <= 1 || !(floor.is(Vegetation.block("abystone")) || floor.is(Vegetation.block("fusedabyssalsand"))
                || floor.is(Vegetation.block("abyssalsand")))) return false;
        if (!place(world, ground, ruin, read(world, ruin), rng)) return false;
        if (world.getBlockEntity(ground.offset(0,-7,-3)) instanceof ChestBlockEntity chest) chest.setLootTable(CORRIDOR, rng.nextLong());
        if (world.getBlockEntity(ground.offset(0,1,1)) instanceof ChestBlockEntity chest) chest.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, rng.nextLong());
        return true;
    }

    static boolean chains(WorldGenLevel world, BlockPos point, RandomSource rng) {
        if (rng.nextFloat() >= .01F) return false;
        int length = 5 + rng.nextInt(35);
        int bottom = 255 - length * 6;
        int rise = 0;
        while (bottom + rise < 255 && !world.isEmptyBlock(point.atY(bottom + rise + 1))) rise++;
        length -= rise / 6;
        var foot = point.atY(bottom + rise);
        boolean attached = !world.isEmptyBlock(foot) || !world.isEmptyBlock(foot.below());
        var stone = Vegetation.block("abystone").defaultBlockState();
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            int a = Math.min(Math.abs(x),Math.abs(z)), b = Math.max(Math.abs(x),Math.abs(z));
            int layers = b <= 1 ? 3 : b == 2 ? (a <= 1 ? 2 : 1) : a <= 1 ? 1 : 0;
            for (int dy = 0; dy < layers; dy++) {
                if (attached) world.setBlock(foot.offset(x,dy,z),stone,2);
                world.setBlock(point.offset(x,0,z).atY(255-dy),stone,2);
            }
        }
        var repeat = read(world, link);
        for (int i = 0; i < length; i++) {
            boolean end = i + 1 == length;
            place(world,foot.above(6*i),end ? last : link,end ? read(world,last) : repeat,rng);
        }
        return true;
    }
}
