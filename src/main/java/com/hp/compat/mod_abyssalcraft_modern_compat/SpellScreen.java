package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

final class SpellScreen extends AbstractContainerScreen<SpellMenu> {
    private static final ResourceLocation BG = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/gui/container/spellcraft_test.png");
    SpellScreen(SpellMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 238;
    }
    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g, mx, my, partial);
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
    }
    @Override protected void renderBg(GuiGraphics g, float tick, int x, int y) {
        g.blit(BG, leftPos, topPos, 0, 0, imageWidth, imageHeight);
    }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        var spell = Scroll.read(menu.getSlot(6).getItem());
        g.drawString(font, spell == null ? title : Component.translatable(spell.key()), 15, 15, 0x19404a, false);
        if (spell != null) {
            g.drawString(font, spell.expense(), 15, 26, 0x404040, false);
            g.drawString(font, spell.type(), 15, 37, 0x8a580b, false);
        }
        if (menu.book.getItem() instanceof Tome book)
            g.drawString(font, (int)book.energy(menu.book) + "/" + book.capacity(menu.book) + " PE", 14, 51, 0x404040, false);
        g.drawString(font, playerInventoryTitle, 7, 146, 0x404040, false);
    }
}
