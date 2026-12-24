package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.List;

final class GatewayRoute {
    static final List<String> PORTALS = List.of("abyportal", "dreadportal", "omotholportal");
    static final List<String> KEYS = List.of("gatewaykey", "gatewaykeydl", "gatewaykeyjzh");
    static final List<String> FRAMES = List.of("abystone", "dreadstone", "omotholstone");
    static final List<String> WORLDS = List.of("minecraft:overworld", "abyssalcraft:abyssal_wasteland",
            "abyssalcraft:dreadlands", "abyssalcraft:omothol", "abyssalcraft:dark_realm");

    static int select(int tier, String dimension, boolean sneaking) {
        int world = WORLDS.indexOf(dimension);
        if (world < 0) return -1;
        if (world > tier + 1 && tier != 2) return -2;
        if (world == 0) return 0;
        if (world >= 3) return 2;
        return Math.min(tier, sneaking ? world - 1 : world);
    }

    static String destination(int type, String from) {
        return WORLDS.get(WORLDS.get(type + 1).equals(from) ? type : type + 1);
    }
}
