package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

final class SpiritScreen extends AbstractContainerScreen<SpiritMenu> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/gui/container/configurator.png");
    private final Button[] switches = new Button[2];

    SpiritScreen(SpiritMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }
    @Override protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
        for (int i = 0; i < 2; i++) {
            int id = i;
            switches[i] = addRenderableWidget(Button.builder(Component.literal(Boolean.toString(menu.flag(i))), button ->
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
                    .bounds(leftPos + 122, topPos + 36 + i * 21, 40, 20).build());
        }
    }
    @Override protected void extractLabels(GuiGraphicsExtractor gui, int x, int y) {
        super.extractLabels(gui, x, y);
        for (int i = 0; i < 2; i++)
            gui.text(font, Component.translatable("tooltip.configurator.filter." + i), 8, 43 + i * 17, 0xFF404040, false);
    }
    @Override public void extractBackground(GuiGraphicsExtractor gui, int x, int y, float tick) {
        for (int i = 0; i < 2; i++) switches[i].setMessage(Component.literal(Boolean.toString(menu.flag(i))));
        super.extractBackground(gui, x, y, tick);
        gui.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0F, 0F, imageWidth, imageHeight, 256, 256);
    }
}
