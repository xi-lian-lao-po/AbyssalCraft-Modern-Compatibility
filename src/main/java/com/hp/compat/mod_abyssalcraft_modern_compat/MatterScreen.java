package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

final class MatterScreen extends AbstractContainerScreen<MatterMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Catalog.NS,
            "textures/gui/container/materializer.png");
    private boolean dragging;

    MatterScreen(MatterMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }
    @Override protected void renderLabels(GuiGraphics graphics, int x, int y) {
        var heading = title;
        var lower = playerInventoryTitle;
        int quote = menu.quote();
        if (quote > 0 && quote <= MaterializerText.lines.size()) {
            var lines = MaterializerText.lines.get(quote - 1);
            heading = Component.literal(lines.get(0));
            if (lines.size() > 1) lower = Component.literal(lines.get(1));
        }
        graphics.drawString(font, heading, (imageWidth - font.width(heading)) / 2, 6, 4210752, false);
        graphics.drawString(font, lower, 8, imageHeight - 94, 4210752, false);
    }
    @Override protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int range = menu.maxOffset();
        int scroll = range > 0 ? Math.min(39, 39 * menu.offset() / range) : 0;
        g.blit(TEXTURE, leftPos + 151, topPos + 15 + scroll, range > 0 ? 176 : 188, 14, 12, 15);
        if (menu.quote() > 0) g.blit(TEXTURE, leftPos - 17, topPos + 2, 176, 29, 15, 22);
    }
    @Override public void render(GuiGraphics graphics, int x, int y, float partial) {
        renderBackground(graphics, x, y, partial);
        super.render(graphics, x, y, partial);
        renderTooltip(graphics, x, y);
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
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && menu.maxOffset() > 0 && x >= leftPos + 151 && x < leftPos + 163
                && y >= topPos + 15 && y < topPos + 69) {
            dragging = true;
            drag(y);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (!dragging) return super.mouseDragged(x, y, button, dx, dy);
        drag(y);
        return true;
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        if (!dragging) return super.mouseReleased(x, y, button);
        dragging = false;
        return true;
    }
}
