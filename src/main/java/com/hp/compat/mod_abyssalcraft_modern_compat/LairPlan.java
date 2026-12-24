package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import java.util.function.IntUnaryOperator;

final class LairPlan {
    record Site(int x, int z, int type) {}
    private final Map<Long, List<Site>> cells = new HashMap<>();

    private static long key(int x, int z) {
        return (long)x << 32 | (z & 0xffffffffL);
    }

    // 原版用新入口和已有模板的西北角比较。检查和登记必须在同一临界区内。
    synchronized Site reserve(int x, int z, int distance, IntUnaryOperator roll) {
        for (int u = (x - distance) >> 7; u <= (x + distance) >> 7; u++) {
            for (int v = (z - distance) >> 7; v <= (z + distance) >> 7; v++) {
                var sites = cells.get(key(u, v));
                if (sites == null) continue;
                for (var site : sites) {
                    long dx = site.x - x, dz = site.z - z;
                    if (dx * dx + dz * dz <= distance * distance) return null;
                }
            }
        }
        int type = 1 + roll.applyAsInt(3);
        var site = new Site(x - 6, z - (type == 1 ? 27 : type == 2 ? 21 : 19), type);
        cells.computeIfAbsent(key(site.x >> 7, site.z >> 7), k -> new ArrayList<>()).add(site);
        return site;
    }

    synchronized void cancel(Site site) {
        long id = key(site.x >> 7, site.z >> 7);
        var sites = cells.get(id);
        if (sites != null && sites.remove(site) && sites.isEmpty()) cells.remove(id);
    }

    static String facing(int type, String marker) {
        return switch (type) {
            case 1 -> switch (marker) {
                case "statue1", "statue2", "statue3", "statue4" -> "east";
                case "statue5", "statue6", "statue7", "statue8" -> "west";
                default -> null;
            };
            case 2 -> switch (marker) {
                case "statue1" -> "east";
                case "statue2" -> "south";
                case "statue3" -> "west";
                default -> null;
            };
            case 3 -> marker.equals("statue1") ? "south" : null;
            default -> null;
        };
    }

    static String statue(boolean functional, IntUnaryOperator roll) {
        if (roll.applyAsInt(10) < 6) return null;
        boolean active = roll.applyAsInt(5) == 0 && functional;
        return (active ? "statue/" : "decorativestatue/") + roll.applyAsInt(7);
    }
}
