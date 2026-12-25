package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

final class ToolKeys {
    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(Catalog.NS, "category"));
    private static final KeyMapping STAFF = new KeyMapping("key.staff_mode.desc", GLFW.GLFW_KEY_M, CATEGORY);
    private static final KeyMapping CAPTURE = new KeyMapping("key.use_cage.desc", GLFW.GLFW_KEY_N, CATEGORY);

    private static final KeyMapping TABLET = new KeyMapping("key.configurator_mode.desc", GLFW.GLFW_KEY_V, CATEGORY);
    private static final KeyMapping FILTER = new KeyMapping("key.configurator_filter.desc", GLFW.GLFW_KEY_B, CATEGORY);
    private static final KeyMapping CLEAR = new KeyMapping("key.configurator_path.desc", GLFW.GLFW_KEY_G, CATEGORY);

    static void display(long[] path) {
        var mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null) SpiritTablet.particles(mc.level, path, 15, mc.player.position());
    }
    static void register(IEventBus bus) {
        bus.addListener((RegisterKeyMappingsEvent event) -> {
            event.registerCategory(CATEGORY);
            event.register(STAFF);
            event.register(CAPTURE);
            event.register(TABLET);
            event.register(FILTER);
            event.register(CLEAR);
        });
        NeoForge.EVENT_BUS.addListener(ToolKeys::tick);
    }
    private static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player != null && mc.level != null && !mc.isPaused()) VoidDust.scatter(mc.level, player.blockPosition());
        boolean active = player != null && mc.screen == null && !player.isSpectator();
        boolean tablet = active && player.isHolding(stack -> stack.getItem() instanceof SpiritTablet);
        while (TABLET.consumeClick()) if (tablet) ToolAction.TABLET.send();
        while (FILTER.consumeClick()) if (tablet) ToolAction.FILTER.send();
        while (CLEAR.consumeClick()) if (tablet) ToolAction.CLEAR.send();
        while (STAFF.consumeClick())
            if (active && player.isHolding(stack -> stack.getItem() instanceof GatekeeperStaff)) ToolAction.STAFF.send();
        while (CAPTURE.consumeClick())
            if (active && player.isHolding(stack -> stack.getItem() instanceof DimensionalCage && !DimensionalCage.occupied(stack)))
                ToolAction.CAPTURE.send();
    }
}
