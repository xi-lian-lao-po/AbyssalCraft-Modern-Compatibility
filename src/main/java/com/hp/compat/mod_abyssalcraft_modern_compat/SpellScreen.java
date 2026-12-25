package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

final class SpellScreen extends AbstractContainerScreen<SpellMenu> {
    private static final Identifier BG = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/gui/container/spellcraft_test.png");
    SpellScreen(SpellMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 238);
    }
    @Override public void extractBackground(GuiGraphicsExtractor g, int x, int y, float tick) {
        super.extractBackground(g, x, y, tick);
        g.blit(RenderPipelines.GUI_TEXTURED, BG, leftPos, topPos, 0F, 0F, imageWidth, imageHeight, 256, 256);
    }
    @Override protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
        var spell = Scroll.read(menu.getSlot(6).getItem());
        g.text(font, spell == null ? title : Component.translatable(spell.key()), 15, 15, 0xFF19404A, false);
        if (spell != null) {
            g.text(font, spell.expense(), 15, 26, 0xFF404040, false);
            g.text(font, spell.type(), 15, 37, 0xFF8A580B, false);
        }
        if (menu.book.getItem() instanceof Tome book)
            g.text(font, (int)book.energy(menu.book) + "/" + book.capacity(menu.book) + " PE", 14, 51, 0xFF404040, false);
        g.text(font, playerInventoryTitle, 7, 146, 0xFF404040, false);
    }
}
