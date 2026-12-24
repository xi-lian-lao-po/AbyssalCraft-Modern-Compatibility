package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import static net.minecraft.core.Direction.*;

final class MinePlan {
    enum Kind { ROOM, CROSS, CORRIDOR, STAIRS, ENTRY }
    record Section(Kind kind, BoundingBox b, Direction direction, boolean rails) {
        int[] data() {
            return new int[]{kind.ordinal(), b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ(),
                    direction.get2DDataValue(), rails ? 1 : 0};
        }
        static Section read(int[] row) {
            if (row.length != 9 || row[0] < 0 || row[0] >= Kind.values().length)
                throw new IllegalArgumentException("Invalid mineshaft section");
            return new Section(Kind.values()[row[0]], new BoundingBox(row[1], row[2], row[3], row[4], row[5], row[6]),
                    Direction.from2DDataValue(row[7]), row[8] != 0);
        }
    }
    final List<Section> parts = new ArrayList<>();
    private final List<Section> entries = new ArrayList<>();
    private final Random rng;
    private final int originX, originZ;

    MinePlan(Random random, int x, int z, int sea) {
        rng = random;
        originX = x;
        originZ = z;
        var room = new BoundingBox(x, 50, z, x + 7 + rng.nextInt(6), 54 + rng.nextInt(6), z + 7 + rng.nextInt(6));
        parts.add(new Section(Kind.ROOM, room, SOUTH, false));
        for (var side : List.of(NORTH, SOUTH, WEST, EAST)) {
            boolean ns = side.getAxis() == Axis.Z;
            int span = ns ? room.getXSpan() : room.getZSpan();
            for (int i = 0; i < span; i += 4) {
                i += rng.nextInt(span);
                if (i + 3 > span) break;
                int y = 51 + rng.nextInt(Math.max(1, room.getYSpan() - 4));
                int startX = ns ? x + i : side == WEST ? x - 1 : room.maxX() + 1;
                int startZ = !ns ? z + i : side == NORTH ? z - 1 : room.maxZ() + 1;
                var b = connect(startX, y, startZ, side, 0);
                if (b == null) continue;
                int dx = side == WEST ? x : room.maxX() - 1, dz = side == NORTH ? z : room.maxZ() - 1;
                var door = ns ? new BoundingBox(b.minX(), b.minY(), dz, b.maxX(), b.maxY(), dz + 1)
                        : new BoundingBox(dx, b.minY(), b.minZ(), dx + 1, b.maxY(), b.maxZ());
                entries.add(new Section(Kind.ENTRY, door, SOUTH, false));
            }
        }
        var total = BoundingBox.encapsulatingBoxes(parts.stream().map(Section::b).toList()).orElseThrow();
        int top = total.getYSpan() + 1;
        if (top < sea - 10) top += rng.nextInt(sea - 10 - top);
        int shift = top - total.maxY();
        parts.addAll(1, entries);
        parts.replaceAll(p -> new Section(p.kind, p.b.moved(0, shift, 0), p.direction, p.rails));
    }

    private BoundingBox connect(int x, int y, int z, Direction dir, int depth) {
        if (depth > 8 || Math.abs(x - originX) > 80 || Math.abs(z - originZ) > 80) return null;
        int roll = rng.nextInt(100);
        Kind kind = roll >= 80 ? Kind.CROSS : roll >= 70 ? Kind.STAIRS : Kind.CORRIDOR;
        boolean cross = kind == Kind.CROSS, corridor = kind == Kind.CORRIDOR;
        int bottom = kind == Kind.STAIRS ? y - 5 : y;
        int top = y + 2 + (cross && rng.nextInt(4) == 0 ? 4 : 0);
        int length = corridor ? (rng.nextInt(3) + 2) * 5 : cross ? 5 : 9;
        boolean ns = dir.getAxis() == Axis.Z;
        for (; length > 0; length -= 5) {
            int left = x - (dir == WEST ? length - 1 : cross && ns ? 1 : 0);
            int north = z - (dir == NORTH ? length - 1 : cross && !ns ? 1 : 0);
            int width = cross ? 5 : 3;
            var b = new BoundingBox(left, bottom, north, left + (ns ? width : length) - 1, top, north + (ns ? length : width) - 1);
            if (parts.stream().anyMatch(other -> other.b.intersects(b))) {
                if (corridor) continue;
                return null;
            }
            parts.add(new Section(kind, b, dir, corridor && rng.nextInt(3) == 0));
            if (cross) crossing(b, dir, depth + 1);
            else if (corridor) tunnel(b, dir, depth + 1);
            else exit(b, dir, bottom, 0, depth + 1);
            return b;
        }
        return null;
    }
    private void exit(BoundingBox b, Direction d, int y, int offset, int depth) {
        int x = d == WEST ? b.minX() - 1 : d == EAST ? b.maxX() + 1 : b.minX() + offset;
        int z = d == NORTH ? b.minZ() - 1 : d == SOUTH ? b.maxZ() + 1 : b.minZ() + offset;
        connect(x, y, z, d, depth);
    }
    private void crossing(BoundingBox b, Direction dir, int depth) {
        for (var side : List.of(NORTH, SOUTH, WEST, EAST))
            if (side != dir.getOpposite()) exit(b, side, b.minY(), 1, depth);
        if (b.getYSpan() > 3) for (var side : List.of(NORTH, WEST, EAST, SOUTH))
            if (rng.nextBoolean()) exit(b, side, b.minY() + 4, 1, depth);
    }
    private void tunnel(BoundingBox b, Direction dir, int depth) {
        int choice = rng.nextInt(4);
        int height = b.minY() - 1 + rng.nextInt(3);
        boolean ns = dir.getAxis() == Axis.Z;
        int span = ns ? b.getZSpan() : b.getXSpan();
        if (choice < 2) exit(b, dir, height, 0, depth);
        else {
            var side = ns ? (choice == 2 ? WEST : EAST) : (choice == 2 ? NORTH : SOUTH);
            exit(b, side, height, dir == EAST || dir == SOUTH ? span - 4 : 0, depth);
        }
        if (depth >= 8) return;
        for (int i = 3; i + 3 < span; i += 5) {
            int branch = rng.nextInt(5);
            if (branch > 1) continue;
            // 原作南北向巷道的侧枝采用南和西，保留碰撞失败和随后的随机序列。
            if (ns) connect(branch == 0 ? b.minX() - 1 : b.maxX() + 1, b.minY(), b.minZ() + i,
                    branch == 0 ? SOUTH : WEST, depth + 1);
            else exit(b, branch == 0 ? NORTH : SOUTH, b.minY(), i, depth + 1);
        }
    }
}
