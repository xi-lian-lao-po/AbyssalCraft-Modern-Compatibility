package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

final class ProcessingScreen extends AbstractContainerScreen<ProcessingMenu> {
    private final Identifier background;
    ProcessingScreen(ProcessingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        background = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/gui/container/"
                + (menu.transmute ? "transmutator" : "crystallizer") + ".png");
    }
    @Override protected void extractLabels(GuiGraphicsExtractor graphics, int x, int y) {
        // 原版转化器与结晶器均为深色底图，标题居中且两行文字均使用白色。
        graphics.text(font, title, (imageWidth - font.width(title)) / 2, 6, 0xFFFFFFFF, false);
        graphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFFFFFFFF, false);
    }
    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, background, leftPos, topPos, 0F, 0F, imageWidth, imageHeight, 256, 256);
        int flame = menu.height();
        if (flame >= 0) graphics.blit(RenderPipelines.GUI_TEXTURED, background,
                leftPos + (menu.transmute ? 57 : 56), topPos + 48 - flame, 176F, 12F - flame, 14, flame + 2, 256, 256);
        graphics.blit(RenderPipelines.GUI_TEXTURED, background, leftPos + 79, topPos + 34, 176F, 14F,
                menu.width() + 1, 16, 256, 256);
    }
}
