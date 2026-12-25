package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

final class MatterScreen extends AbstractContainerScreen<MatterMenu> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Catalog.NS,
            "textures/gui/container/materializer.png");
    private boolean dragging;

    MatterScreen(MatterMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }
    @Override protected void extractLabels(GuiGraphicsExtractor graphics, int x, int y) {
        var heading = title;
        var lower = playerInventoryTitle;
        int quote = menu.quote();
        if (quote > 0 && quote <= MaterializerText.lines.size()) {
            var lines = MaterializerText.lines.get(quote - 1);
            heading = Component.literal(lines.get(0));
            if (lines.size() > 1) lower = Component.literal(lines.get(1));
        }
        graphics.text(font, heading, (imageWidth - font.width(heading)) / 2, 6, 0xFF404040, false);
        graphics.text(font, lower, 8, imageHeight - 94, 0xFF404040, false);
    }
    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.extractBackground(g, mouseX, mouseY, partial);
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0F, 0F, imageWidth, imageHeight, 256, 256);
        int range = menu.maxOffset();
        int scroll = range > 0 ? Math.min(39, 39 * menu.offset() / range) : 0;
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos + 151, topPos + 15 + scroll,
                range > 0 ? 176F : 188F, 14F, 12, 15, 256, 256);
        if (menu.quote() > 0) g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos - 17, topPos + 2, 176F, 29F, 15, 22, 256, 256);
    }

    private void scroll(int row) {
        int target = Mth.clamp(row, 0, menu.maxOffset());
        if (target != menu.offset() && minecraft != null && minecraft.gameMode != null) {
            menu.clickMenuButton(minecraft.player, target);
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, target);
        }
    }
    private void drag(double y) { scroll((int)Math.round((y - topPos - 22.5) * menu.maxOffset() / 39)); }
    @Override public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (menu.maxOffset() == 0) return super.mouseScrolled(x, y, scrollX, scrollY);
        scroll(menu.offset() - (int)Math.signum(scrollY));
        return true;
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x(), y = event.y();
        if (event.button() == 0 && menu.maxOffset() > 0 && x >= leftPos + 151 && x < leftPos + 163
                && y >= topPos + 15 && y < topPos + 69) {
            dragging = true;
            drag(y);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return super.mouseDragged(event, dx, dy);
        drag(event.y());
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (!dragging) return super.mouseReleased(event);
        dragging = false;
        return true;
    }
}
