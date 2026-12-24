package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

enum ToolAction {
    STAFF, CAPTURE, TABLET, FILTER, CLEAR;

    record Display(long[] path) {}
    static void display(ServerPlayer player, long[] path) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Display(path));
    }

    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(Compat.MOD_ID, "tools"), () -> "1", "1"::equals, "1"::equals);

    static void register() {
        CHANNEL.messageBuilder(Display.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buf) -> buf.writeLongArray(message.path())).decoder(buf -> new Display(buf.readLongArray()))
                .consumerMainThread((message, ctx) -> ToolKeys.display(message.path())).add();
        CHANNEL.messageBuilder(ToolAction.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((action, buf) -> buf.writeEnum(action)).decoder(buf -> buf.readEnum(ToolAction.class))
                .consumerMainThread((action, ctx) -> action.apply(ctx.get().getSender())).add();
    }
    void send() { CHANNEL.sendToServer(this); }

    private void apply(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator()) return;
        for (var hand : InteractionHand.values()) {
            var stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof SpiritTablet) {
                SpiritTablet.action(player, hand, this);
                if (this == FILTER) return;
            }
            if (this == STAFF && stack.getItem() instanceof GatekeeperStaff) GatekeeperStaff.toggle(player, stack);
            if (this == CAPTURE && stack.getItem() instanceof DimensionalCage cage && cage.tryCapture(player, stack, null)) return;
        }
    }
}
