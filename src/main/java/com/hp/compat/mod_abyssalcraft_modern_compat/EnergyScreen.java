package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

final class EnergyScreen extends AbstractContainerScreen<EnergyMenu> {
    private static final Identifier BACKGROUND = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/gui/container/energycontainer.png");
    private static final Identifier RENDING = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/gui/container/rendingpedestal.png");
    EnergyScreen(EnergyMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }
    @Override protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
    }
    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, menu.rending() ? RENDING : BACKGROUND,
                leftPos, topPos, 0F, 0F, imageWidth, imageHeight, 256, 256);
    }
    @Override protected void extractLabels(GuiGraphicsExtractor graphics, int x, int y) {
        super.extractLabels(graphics, x, y);
        if (menu.rending()) {
            graphics.text(font, "A: " + menu.value(6) + "/100", 55, 29, 0xFF404040, false);
            graphics.text(font, "D: " + menu.value(8) + "/100", 108, 29, 0xFF404040, false);
            graphics.text(font, "O: " + menu.value(10) + "/100", 55, 37, 0xFF404040, false);
            graphics.text(font, "S: " + menu.value(4) + "/200", 108, 37, 0xFF404040, false);
        }
        String label = menu.value(0) + "/" + menu.value(2) + " PE";
        graphics.text(font, label, (imageWidth - font.width(label)) / 2, 20, 0xFF404040, false);
    }
}
