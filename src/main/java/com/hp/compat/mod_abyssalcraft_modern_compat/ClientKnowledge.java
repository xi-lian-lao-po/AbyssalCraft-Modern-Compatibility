package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.BitSet;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.registries.ForgeRegistries;

final class ClientKnowledge {
    private static final ResourceLocation AKLO = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "aklo");
    private static BitSet open;

    static void receive(BitSet updated) { open = updated; }
    static void register() {
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> open = null);
        bus.addListener((ItemTooltipEvent event) -> {
            if (open == null || event.getEntity() == null || event.getEntity() != Minecraft.getInstance().player
                    || event.getToolTip().isEmpty() || ModuleOption.enabled("displayItemNames")) return;
            var name = ForgeRegistries.ITEMS.getKey(event.getItemStack().getItem());
            if (name == null || !name.getNamespace().equals(Catalog.NS)) return;
            int index = Knowledge.condition(name.getPath());
            if (index >= 0 && !open.get(index))
                event.getToolTip().set(0, Component.literal("...What's this?").withStyle(style -> style.withFont(AKLO)));
        });
        bus.addListener((ComputeFovModifierEvent event) -> {
            var player = event.getPlayer();
            if (!player.isUsingItem() || !(player.getUseItem().getItem() instanceof CoralArrow.Longbow)) return;
            float pull = Math.min(1, player.getUseItemRemainingTicks() / 20F);
            event.setNewFovModifier(event.getNewFovModifier() * (1 - pull * pull * .15F));
        });
    }
}
