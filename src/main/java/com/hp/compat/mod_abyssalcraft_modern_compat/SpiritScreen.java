package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

final class SpiritScreen extends AbstractContainerScreen<SpiritMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/gui/container/configurator.png");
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
    @Override protected void renderLabels(GuiGraphics gui, int x, int y) {
        super.renderLabels(gui, x, y);
        for (int i = 0; i < 2; i++)
            gui.drawString(font, Component.translatable("tooltip.configurator.filter." + i), 8, 43 + i * 17, 4210752, false);
    }
    @Override protected void renderBg(GuiGraphics gui, float tick, int x, int y) {
        gui.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
    }
    @Override public void render(GuiGraphics gui, int x, int y, float tick) {
        renderBackground(gui, x, y, tick);
        for (int i = 0; i < 2; i++) switches[i].setMessage(Component.literal(Boolean.toString(menu.flag(i))));
        super.render(gui, x, y, tick);
        renderTooltip(gui, x, y);
    }
}
