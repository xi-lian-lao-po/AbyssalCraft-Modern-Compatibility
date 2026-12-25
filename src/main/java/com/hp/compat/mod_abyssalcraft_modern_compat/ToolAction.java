package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.BitSet;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

enum ToolAction {
    STAFF, CAPTURE, TABLET, FILTER, CLEAR;

    record Names(BitSet open) implements CustomPacketPayload {
        static final Type<Names> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Compat.MOD_ID, "knowledge_names"));
        static final StreamCodec<FriendlyByteBuf, Names> STREAM_CODEC = StreamCodec.of(
                (buf, msg) -> buf.writeBitSet(msg.open()),
                buf -> new Names(buf.readBitSet()));
        @Override public Type<Names> type() { return TYPE; }
    }

    static void names(ServerPlayer player, BitSet open) {
        PacketDistributor.sendToPlayer(player, new Names(open));
    }

    record Display(long[] path) implements CustomPacketPayload {
        static final Type<Display> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Compat.MOD_ID, "spirit_display"));
        static final StreamCodec<FriendlyByteBuf, Display> STREAM_CODEC = StreamCodec.of(
                (buf, msg) -> buf.writeLongArray(msg.path()),
                buf -> new Display(buf.readLongArray()));
        @Override public Type<Display> type() { return TYPE; }
    }

    static void display(ServerPlayer player, long[] path) {
        PacketDistributor.sendToPlayer(player, new Display(path));
    }

    record Action(ToolAction action) implements CustomPacketPayload {
        static final Type<Action> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Compat.MOD_ID, "tool_action"));
        static final StreamCodec<FriendlyByteBuf, Action> STREAM_CODEC = StreamCodec.of(
                (buf, msg) -> buf.writeEnum(msg.action()),
                buf -> new Action(buf.readEnum(ToolAction.class)));
        @Override public Type<Action> type() { return TYPE; }
    }

    static void register(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent event) -> {
            var registrar = event.registrar("2");
            registrar.playToClient(Names.TYPE, Names.STREAM_CODEC,
                    (message, context) -> context.enqueueWork(() -> ClientKnowledge.receive(message.open())));
            registrar.playToClient(Display.TYPE, Display.STREAM_CODEC,
                    (message, context) -> context.enqueueWork(() -> ToolKeys.display(message.path())));
            registrar.playToServer(Action.TYPE, Action.STREAM_CODEC,
                    (message, context) -> context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer player) message.action().apply(player);
                    }));
        });
    }

    void send() {
        ClientSend.send(new Action(this));
    }

    // 仅在客户端调用路径加载 ClientPacketDistributor，避免专用服务端引用客户端类。
    private static final class ClientSend {
        static void send(CustomPacketPayload payload) {
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(payload);
        }
    }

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
