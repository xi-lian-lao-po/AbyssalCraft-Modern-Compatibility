package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

final class ProcessingScreen extends AbstractContainerScreen<ProcessingMenu> {
    private final ResourceLocation background;
    ProcessingScreen(ProcessingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        background = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/gui/container/"
                + (menu.transmute ? "transmutator" : "crystallizer") + ".png");
    }
    @Override protected void renderLabels(GuiGraphics graphics, int x, int y) {
        if (!menu.transmute) {
            super.renderLabels(graphics, x, y);
            return;
        }
        graphics.drawString(font, title, (imageWidth - font.width(title)) / 2, 6, 0xffffff, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xffffff, false);
    }
    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(background, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int flame = menu.height();
        if (flame >= 0) graphics.blit(background, leftPos + (menu.transmute ? 57 : 56), topPos + 48 - flame, 176, 12 - flame, 14, flame + 2);
        graphics.blit(background, leftPos + 79, topPos + 34, 176, 14, menu.width() + 1, 16);
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
