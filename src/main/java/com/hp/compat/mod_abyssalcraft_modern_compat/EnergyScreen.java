package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

final class EnergyScreen extends AbstractContainerScreen<EnergyMenu> {
    private static final ResourceLocation BACKGROUND = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/gui/container/energycontainer.png");
    private static final ResourceLocation RENDING = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/gui/container/rendingpedestal.png");
    EnergyScreen(EnergyMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }
    @Override protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
    }
    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(menu.rending() ? RENDING : BACKGROUND, leftPos, topPos, 0, 0, imageWidth, imageHeight);
    }
    @Override protected void renderLabels(GuiGraphics graphics, int x, int y) {
        super.renderLabels(graphics, x, y);
        if (menu.rending()) {
            graphics.drawString(font, "A: " + menu.value(6) + "/100", 55, 29, 0x404040, false);
            graphics.drawString(font, "D: " + menu.value(8) + "/100", 108, 29, 0x404040, false);
            graphics.drawString(font, "O: " + menu.value(10) + "/100", 55, 37, 0x404040, false);
            graphics.drawString(font, "S: " + menu.value(4) + "/200", 108, 37, 0x404040, false);
        }
        String label = menu.value(0) + "/" + menu.value(2) + " PE";
        graphics.drawString(font, label, (imageWidth - font.width(label)) / 2, 20, 0x404040, false);
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
