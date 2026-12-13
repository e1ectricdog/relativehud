package net.electricdog.relativehud.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public record Rect(int x, int y, int width, int height) {
    public int right() {
        return x + width;
    }

    public int bottom() {
        return y + height;
    }

    public boolean contains(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < right() && mouseY >= y && mouseY < bottom();
    }

    public void fill(GuiGraphicsExtractor graphics, int color) {
        graphics.fill(x, y, right(), bottom(), color);
    }

    public void outline(GuiGraphicsExtractor graphics, int color) {
        graphics.fill(x, y, right(), y + 1, color);
        graphics.fill(x, bottom() - 1, right(), bottom(), color);
        graphics.fill(x, y + 1, x + 1, bottom() - 1, color);
        graphics.fill(right() - 1, y + 1, right(), bottom() - 1, color);
    }
}