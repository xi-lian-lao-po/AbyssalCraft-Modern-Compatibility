package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;

// 使用玩家持久数据，按资源名记录首次触发，跨维度和克隆保持同一份研究记录。
final class Knowledge {
    private static final String KEY = Compat.MOD_ID + "_knowledge";
    static void register() {
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST, (LivingDeathEvent event) -> {
            if (!(event.getEntity() instanceof Player) && event.getSource().getEntity() instanceof ServerPlayer player)
                unlock(player, "entity", EntityType.getKey(event.getEntity().getType()).toString());
        });
        bus.addListener((TickEvent.PlayerTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player && player.tickCount % 200 == 0)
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
        if (!known.getBoolean(id)) known.putBoolean(id, true);
    }
    static boolean known(Player player, String condition) {
        if (condition.equals("-")) return true;
        String[] pair = condition.split(":", 2);
        var known = entries(player).getCompound(pair[0]);
        String prefix = pair[0].equals("misc") ? "" : Catalog.PREFIX;
        for (String id : pair[1].split(",")) if (known.getBoolean(prefix + id)) return true;
        return false;
    }
    static boolean catalyst(Player player) {
        var kills = entries(player).getCompound("entity");
        return kills.getBoolean("abyssalcraft:dragonboss") && kills.getBoolean("abyssalcraft:chagaroth")
                && kills.getBoolean("abyssalcraft:jzahar") && kills.getBoolean("abyssalcraft:shadowboss");
    }
}
