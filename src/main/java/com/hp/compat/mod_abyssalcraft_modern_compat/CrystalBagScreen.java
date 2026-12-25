package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

final class CrystalBagScreen extends AbstractContainerScreen<CrystalBag.Menu> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/gui/container/crystalbag.png");
    private final int split;
    CrystalBagScreen(CrystalBag.Menu menu, Inventory player, Component title) {
        super(menu, player, title);
        split = 17 + 18 * (menu.capacity / 9);
        imageHeight = split + 101;
        inventoryLabelY = imageHeight - 96;
    }
    @Override protected void renderBg(GuiGraphics graphics, float tick, int mouseX, int mouseY) {
        graphics.blit(SKIN, leftPos, topPos, 0, 0, imageWidth, split);
        graphics.blit(SKIN, leftPos, topPos + split, 0, 160, imageWidth, 96);
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
        renderBackground(graphics, mouseX, mouseY, tick);
        super.render(graphics, mouseX, mouseY, tick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
