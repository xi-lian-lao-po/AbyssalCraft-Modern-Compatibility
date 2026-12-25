package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

final class TransformerScreen extends AbstractContainerScreen<TransformerMenu> {
    private static final Identifier BACKGROUND = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/gui/container/statetransformer.png");
    private final Component insert = Component.translatable("gui.abyssalcraft.statetransformer.insert");
    private final Component extract = Component.translatable("gui.abyssalcraft.statetransformer.extract");
    private Button mode;

    TransformerScreen(TransformerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 238);
        inventoryLabelY = 144;
    }
    @Override protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
        mode = addRenderableWidget(Button.builder(insert, button -> {
            if (minecraft.gameMode != null && menu.progress() == 0)
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 1 - menu.mode());
        }).bounds(leftPos + 2, topPos + 95, 40, 20).build());
    }
    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        mode.active = menu.progress() == 0;
        mode.setMessage(menu.mode() == 0 ? insert : extract);
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0F, 0F, imageWidth, imageHeight, 256, 256);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos + 6, topPos + 43, 176F, 14F,
                1 + menu.progress() * 24 / 200, 16, 256, 256);
    }
}
