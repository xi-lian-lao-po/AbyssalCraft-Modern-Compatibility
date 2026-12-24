package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import static net.minecraft.core.Direction.*;

final class StrongholdPlan {
    enum Type {
        Straight(40, 0, -1, -1, 5, 5, 7),
        Prison(5, 5, -1, -1, 9, 5, 11),
        LeftTurn(20, 0, -1, -1, 5, 5, 5),
        RightTurn(20, 0, -1, -1, 5, 5, 5),
        RoomCrossing(10, 6, -4, -1, 11, 7, 11),
        StairsStraight(5, 5, -1, -7, 5, 11, 8),
        Stairs(5, 5, -1, -7, 5, 11, 5),
        Crossing(5, 4, -4, -3, 10, 9, 11),
        ChestCorridor(5, 4, -1, -1, 5, 5, 7),
        PortalRoom(20, 1, -4, -1, 11, 8, 16),
        Corridor(0, 0, -1, -1, 5, 5, 4);
        final int weight, limit, dx, dy, width, height, length;
        Type(int weight, int limit, int dx, int dy, int width, int height, int length) {
            this.weight = weight;
            this.limit = limit;
            this.dx = dx;
            this.dy = dy;
            this.width = width;
            this.height = height;
            this.length = length;
        }
        BoundingBox box(int x, int y, int z, Direction direction, int size) {
            return BoundingBox.orientBox(x, y, z, dx, dy, 0, width, height, size, direction);
        }
    }
    record Room(Type type, BoundingBox box, Direction facing, int depth, int door, int options) {
        boolean has(int mask) { return (options & mask) != 0; }
        boolean ns() { return facing.getAxis() == Direction.Axis.Z; }
        int length() { return ns() ? box.getZSpan() : box.getXSpan(); }
        int[] save() {
            return new int[]{type.ordinal(), box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ(),
                    facing.get2DDataValue(), depth, door, options};
        }
        static Room read(int[] v) {
            if (v.length != 11 || v[0] < 0 || v[0] >= Type.values().length || v[9] < 0 || v[9] > 3 || v[10] < 0 || v[10] > 15)
                throw new IllegalArgumentException("Invalid stronghold piece");
            return new Room(Type.values()[v[0]], new BoundingBox(v[1], v[2], v[3], v[4], v[5], v[6]),
                    Direction.from2DDataValue(v[7]), v[8], v[9], v[10]);
        }
    }
    // 并发生成的不同要塞不能共用旧版静态权重、前一部件和待处理队列。
    private final Random rng;
    private final int startX, startZ;
    private final ArrayList<Room> rooms = new ArrayList<>();
    private final ArrayList<Room> pending = new ArrayList<>();
    private final int[] used = new int[Type.values().length];
    private Type previous;
    private boolean forceCross;

    private StrongholdPlan(Random rng, int x, int z) {
        this.rng = rng;
        this.startX = x;
        this.startZ = z;
    }
    static List<Room> create(Random rng, int x, int z, int sea) {
        StrongholdPlan plan;
        do {
            plan = new StrongholdPlan(rng, x, z);
            plan.grow(sea);
        } while (plan.used[Type.PortalRoom.ordinal()] == 0);
        return List.copyOf(plan.rooms);
    }
    private void grow(int sea) {
        var direction = List.of(NORTH, EAST, SOUTH, WEST).get(rng.nextInt(4));
        var root = new Room(Type.Stairs, new BoundingBox(startX, 64, startZ, startX + 4, 74, startZ + 4), direction, 0, 0, 0);
        rooms.add(root);
        forceCross = true;
        extend(root);
        while (!pending.isEmpty()) extend(pending.remove(rng.nextInt(pending.size())));
        var limits = BoundingBox.encapsulatingBoxes(rooms.stream().map(Room::box).toList()).orElseThrow();
        int top = limits.getYSpan() + 1;
        if (top < sea - 10) top += rng.nextInt(sea - 10 - top);
        int dy = top - limits.maxY();
        rooms.replaceAll(r -> new Room(r.type, r.box.moved(0, dy, 0), r.facing, r.depth, r.door, r.options));
    }
    private void extend(Room r) {
        switch (r.type) {
            case Straight -> {
                connect(r, r.facing, 1, 1);
                if (r.has(1)) side(r, false, 1, 2);
                if (r.has(2)) side(r, true, 1, 2);
            }
            case Stairs, Prison, StairsStraight, ChestCorridor -> connect(r, r.facing, 1, 1);
            case LeftTurn, RightTurn -> side(r, (r.facing != NORTH && r.facing != EAST) != (r.type == Type.RightTurn), 1, 1);
            case RoomCrossing -> {
                connect(r, r.facing, 4, 1);
                side(r, false, 1, 4);
                side(r, true, 1, 4);
            }
            case Crossing -> {
                int low = r.facing == WEST || r.facing == NORTH ? 5 : 3;
                connect(r, r.facing, 5, 1);
                if (r.has(1)) side(r, false, low, 1);
                if (r.has(2)) side(r, false, 8 - low, 7);
                if (r.has(4)) side(r, true, low, 1);
                if (r.has(8)) side(r, true, 8 - low, 7);
            }
            case Corridor, PortalRoom -> {}
        }
    }
    private void side(Room r, boolean positive, int height, int offset) {
        connect(r, r.ns() ? positive ? EAST : WEST : positive ? SOUTH : NORTH, offset, height);
    }
    private void connect(Room r, Direction dir, int offset, int height) {
        BoundingBox b = r.box;
        int x = dir == EAST ? b.maxX() + 1 : dir == WEST ? b.minX() - 1 : b.minX() + offset;
        int z = dir == SOUTH ? b.maxZ() + 1 : dir == NORTH ? b.minZ() - 1 : b.minZ() + offset;
        if (r.depth > 50 || Math.abs(x - startX) > 112 || Math.abs(z - startZ) > 112) return;
        Room child = choose(x, b.minY() + height, z, dir, r.depth + 1);
        if (child != null) {
            rooms.add(child);
            pending.add(child);
        }
    }
    private boolean available(Type type) {
        return type.weight > 0 && (type.limit == 0 || used[type.ordinal()] < type.limit);
    }
    private Room choose(int x, int y, int z, Direction dir, int depth) {
        int sum = 0;
        boolean remaining = false;
        for (var type : Type.values()) if (available(type)) {
            sum += type.weight;
            if (type.limit > 0) remaining = true;
        }
        if (!remaining) return null;
        if (forceCross) {
            forceCross = false;
            var first = tryPlace(Type.Crossing, x, y, z, dir, depth);
            if (first != null) return first;
        }
        for (int attempt = 0; attempt < 5; attempt++) {
            int selection = rng.nextInt(sum);
            for (var type : Type.values()) {
                if (!available(type) || (selection -= type.weight) >= 0) continue;
                if (type == previous || type == Type.ChestCorridor && depth <= 4 || type == Type.PortalRoom && depth <= 5) break;
                // 碰撞失败继续尝试后续条目，只有权重或深度拒绝才重抽。
                var next = tryPlace(type, x, y, z, dir, depth);
                if (next != null) {
                    previous = type;
                    used[type.ordinal()]++;
                    return next;
                }
            }
        }
        var box = Type.Corridor.box(x, y, z, dir, 4);
        var hit = collision(box);
        if (hit == null || hit.minY() != box.minY() || box.minY() <= 1) return null;
        for (int length = 3; length >= 1; length--) {
            if (length > 1 && hit.intersects(Type.Corridor.box(x, y, z, dir, length - 1))) continue;
            // 旧包的零长度探测盒上下界反向，现代 BoundingBox 会主动交换两端。
            if (length == 1) {
                boolean straddles = switch (dir) {
                    case SOUTH -> hit.minZ() < z && hit.maxZ() >= z;
                    case NORTH -> hit.minZ() <= z && hit.maxZ() > z;
                    case WEST -> hit.minX() <= x && hit.maxX() > x;
                    case EAST -> hit.minX() < x && hit.maxX() >= x;
                    default -> throw new IllegalStateException();
                };
                if (straddles) return null;
            }
            return new Room(Type.Corridor, Type.Corridor.box(x, y, z, dir, length), dir, depth, 0, 0);
        }
        return null;
    }
    private BoundingBox collision(BoundingBox b) {
        for (Room r : rooms) if (r.box.intersects(b)) return r.box;
        return null;
    }
    private Room tryPlace(Type type, int x, int y, int z, Direction dir, int depth) {
        var box = type.box(x, y, z, dir, type.length);
        if (box.minY() <= 10 || collision(box) != null) return null;
        int door = type == Type.PortalRoom ? 2 : Math.max(0, rng.nextInt(5) - 1);
        int options = switch (type) {
            case Straight -> (rng.nextInt(2) == 0 ? 1 : 0) | (rng.nextInt(2) == 0 ? 2 : 0);
            case RoomCrossing -> rng.nextInt(5);
            case Crossing -> (rng.nextBoolean() ? 1 : 0) | (rng.nextBoolean() ? 2 : 0)
                    | (rng.nextBoolean() ? 4 : 0) | (rng.nextInt(3) > 0 ? 8 : 0);
            default -> 0;
        };
        // 旧版两个转角共用左转构造器，权重历史仍按原抽中项分别记录。
        return new Room(type == Type.RightTurn ? Type.LeftTurn : type, box, dir, depth, door, options);
    }
}
