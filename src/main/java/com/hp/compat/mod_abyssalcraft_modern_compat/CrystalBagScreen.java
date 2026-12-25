package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

final class CrystalBagScreen extends AbstractContainerScreen<CrystalBag.Menu> {
    private static final Identifier SKIN = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/gui/container/crystalbag.png");
    private final int split;
    CrystalBagScreen(CrystalBag.Menu menu, Inventory player, Component title) {
        super(menu, player, title, 176, 17 + 18 * (menu.capacity / 9) + 101);
        split = 17 + 18 * (menu.capacity / 9);
        inventoryLabelY = imageHeight - 96;
    }
    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tick) {
        super.extractBackground(graphics, mouseX, mouseY, tick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SKIN, leftPos, topPos, 0F, 0F, imageWidth, split, 256, 256);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SKIN, leftPos, topPos + split, 0F, 160F, imageWidth, 96, 256, 256);
    }
}
