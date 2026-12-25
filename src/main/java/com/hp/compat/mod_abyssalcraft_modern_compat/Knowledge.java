package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

// 使用玩家持久数据，按资源名记录首次触发，跨维度和克隆保持同一份研究记录。
final class Knowledge {
    private static final String KEY = Compat.MOD_ID + "_knowledge";
    private static final java.util.List<String> CONDITIONS = new java.util.ArrayList<>();
    private static final java.util.Map<String, Integer> LOCKS = new java.util.HashMap<>();
    static {
        for (String line : Catalog.lines("name_locks")) {
            var parts = line.split(" ", 2);
            if (!CONDITIONS.contains(parts[1])) CONDITIONS.add(parts[1]);
            LOCKS.put(parts[0], CONDITIONS.indexOf(parts[1]));
        }
    }
    static int condition(String id) { return LOCKS.getOrDefault(id, -1); }
    private static final java.util.Map<ServerPlayer, Integer> pending = new java.util.WeakHashMap<>();

    static void sync(ServerPlayer player) {
        var open = new java.util.BitSet(CONDITIONS.size());
        for (int i = 0; i < CONDITIONS.size(); i++)
            if (ModuleOption.enabled("displayItemNames") || known(player, CONDITIONS.get(i))) open.set(i);
        ToolAction.names(player, open);
    }

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((EntityJoinLevelEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) pending.put(player, 0);
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) sync(player);
        });
        bus.addListener((PlayerEvent.PlayerRespawnEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) sync(player);
        });
        bus.addListener((RegisterCommandsEvent event) ->
                event.getDispatcher().register(net.minecraft.commands.Commands.literal("acunlockallknowledge")
                        .requires(source -> source.hasPermission(4)).executes(context -> {
                            var player = context.getSource().getPlayerOrException();
                            var data = entries(player);
                            boolean all = !data.getBoolean("All");
                            data.putBoolean("All", all);
                            sync(player);
                            player.displayClientMessage(net.minecraft.network.chat.Component.literal(all
                                    ? "All knowledge has been unlocked!" : "All knowledge has been re-locked... kinda!"), false);
                            return 1;
                        })));
        bus.addListener(EventPriority.LOWEST, (LivingDeathEvent event) -> {
            if (!(event.getEntity() instanceof Player) && event.getSource().getEntity() instanceof ServerPlayer player)
                unlock(player, "entity", EntityType.getKey(event.getEntity().getType()).toString());
        });
        bus.addListener((PlayerTickEvent.Post event) -> {
            if (!(event.getEntity() instanceof ServerPlayer player)) return;
            Integer timer = pending.get(player);
            if (timer != null) {
                if (timer < SurfaceOres.SYNC_DELAY.get()) pending.put(player, timer + 1);
                else {
                    pending.remove(player);
                    sync(player);
                }
            }
            if (player.tickCount % 200 == 0)
                player.level().getBiome(player.blockPosition()).unwrapKey().ifPresent(key ->
                        unlock(player, "biome", key.location().toString()));
        });
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player)
                unlock(player, "dimension", event.getTo().location().toString());
        });
    }

    private static CompoundTag child(CompoundTag tag, String name) {
        if (!tag.contains(name, 10)) tag.put(name, new CompoundTag());
        return tag.getCompound(name);
    }

    private static CompoundTag entries(Player player) {
        return child(child(player.getPersistentData(), Player.PERSISTED_NBT_TAG), KEY);
    }

    static void unlock(Player player, String type, String id) {
        var known = child(entries(player), type);
        if (!known.getBoolean(id)) {
            known.putBoolean(id, true);
            if (player instanceof ServerPlayer server && (type.equals("misc") || id.startsWith(Catalog.PREFIX))) sync(server);
        }
    }

    static boolean known(Player player, String condition) {
        if (condition.equals("-") || entries(player).getBoolean("All")) return true;
        String[] pair = condition.split(":", 2);
        var known = entries(player).getCompound(pair[0]);
        String prefix = pair[0].equals("misc") ? "" : Catalog.PREFIX;
        for (String id : pair[1].split(",")) if (known.getBoolean(prefix + id)) return true;
        return false;
    }

    // 催化剂的四首领条件在原版属于类型 11，始终要求真实击杀记录。
    static boolean catalyst(Player player) {
        var kills = entries(player).getCompound("entity");
        return kills.getBoolean("abyssalcraft:dragonboss") && kills.getBoolean("abyssalcraft:chagaroth")
                && kills.getBoolean("abyssalcraft:jzahar") && kills.getBoolean("abyssalcraft:shadowboss");
    }
}
