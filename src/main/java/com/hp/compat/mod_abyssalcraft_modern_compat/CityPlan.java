package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;

final class CityPlan {
    enum Group {
        CITY(18), TEMPLE(200), TOWER(200), STORAGE(300);
        final int distance;
        Group(int distance) { this.distance = distance; }
    }

    record Design(String name, int width, int depth, int lower) {
        int range() {
            return switch (name) {
                case "church", "house", "library" -> 4;
                default -> 8;
            };
        }
        Frame frame(int turn) {
            // 原版民居的交换函数只改了形参。四分之一转仍按未交换的探测尺寸，仓库则显式交换。
            boolean swap = name.equals("storage") && (turn & 1) != 0;
            int w = swap ? depth : width, d = swap ? width : depth;
            boolean west = turn == 1 || turn == 2, north = turn == 2 || turn == 3;
            return new Frame(west ? w : 0, north ? d : 0, west ? -(w/2) : w/2, north ? -(d/2) : d/2);
        }
    }
    record Frame(int x, int z, int centerX, int centerZ) {}
    static final List<Design> BUILDINGS = List.of(
            new Design("bar", 14, 14, 4), new Design("blacksmith", 11, 14, 0),
            new Design("church", 9, 14, 0), new Design("farm", 11, 14, 1),
            new Design("farmhouse", 9, 8, 0), new Design("house", 19, 14, 0),
            new Design("library", 12, 16, 0));
    static final Design TEMPLE = new Design("temple", 28, 28, 0);
    static final Design STORAGE = new Design("storage", 16, 18, 0);

    record Site(Group group, int x, int z) {}
    private final Map<Long, List<Site>> cells = new HashMap<>();

    private static long key(int x, int z) { return ((long)x << 32) | (z & 0xffffffffL); }

    synchronized boolean available(Group group, int x, int z) {
        int r = group.distance;
        for (int u = (x-r) >> 7; u <= (x+r) >> 7; u++) {
            for (int v = (z-r) >> 7; v <= (z+r) >> 7; v++) {
                var sites = cells.get(key(u, v));
                if (sites == null) continue;
                for (var site : sites) {
                    if (site.group != group && site.group != Group.CITY) continue;
                    int limit = site.group.distance;
                    long dx = x-site.x, dz = z-site.z;
                    if (dx*dx + dz*dz <= limit*limit) return false;
                }
            }
        }
        return true;
    }

    synchronized boolean reserve(Site site, int probeX, int probeZ) {
        if (!available(site.group, probeX, probeZ)) return false;
        cells.computeIfAbsent(key(site.x >> 7, site.z >> 7), k -> new ArrayList<>()).add(site);
        return true;
    }

    synchronized void cancel(Site site) {
        long key = key(site.x >> 7, site.z >> 7);
        var list = cells.get(key);
        if (list != null && list.remove(site) && list.isEmpty()) cells.remove(key);
    }
}
