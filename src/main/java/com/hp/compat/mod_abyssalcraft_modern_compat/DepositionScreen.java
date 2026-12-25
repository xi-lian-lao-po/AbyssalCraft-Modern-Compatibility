package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

final class DepositionScreen extends AbstractContainerScreen<DepositionMenu> {
    private static final Identifier BACKGROUND = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/gui/container/energydepositioner.png");
    DepositionScreen(DepositionMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }
    @Override protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
    }
    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0F, 0F, imageWidth, imageHeight, 256, 256);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos + 76, topPos + 38, 176F, 14F,
                menu.progress() * 24 / 200 + 1, 16, 256, 256);
    }
    @Override protected void extractLabels(GuiGraphicsExtractor graphics, int x, int y) {
        super.extractLabels(graphics, x, y);
        String label = menu.stored() + "/10000 PE";
        graphics.text(font, label, (imageWidth - font.width(label)) / 2, 20, 0xFF404040, false);
    }
}
