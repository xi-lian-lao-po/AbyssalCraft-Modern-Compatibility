package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

final class EngraverScreen extends AbstractContainerScreen<EngraverMenu> {
    private static final Identifier BACKGROUND = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/gui/container/engraver.png");
    EngraverScreen(EngraverMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }
    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0F, 0F, imageWidth, imageHeight, 256, 256);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos + 79, topPos + 34, 176F, 14F,
                menu.width() + 1, 16, 256, 256);
    }
}
