package net.electricdog.relativehud.hud;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public class KeystrokesWidget extends Widget {
    private static final int WIDTH = 58;
    private static final int HEIGHT = 72;
    private static final int PRESSED = 0x80FFFFFF;

    @Override
    public WidgetType type() {
        return WidgetType.KEYSTROKES;
    }

    @Override
    protected int width() {
        return Math.round(WIDTH * scale);
    }

    @Override
    protected int height() {
        return Math.round(HEIGHT * scale);
    }

    @Override
    public void draw(GuiGraphicsExtractor graphics, Rect bounds) {
        Minecraft client = Minecraft.getInstance();
        Options options = client.options;
        graphics.pose().pushMatrix();
        graphics.pose().translate(bounds.x(), bounds.y());
        graphics.pose().scale(scale, scale);
        drawMapping(graphics, options.keyUp, new Rect(20, 0, 18, 18));
        drawMapping(graphics, options.keyLeft, new Rect(0, 20, 18, 18));
        drawMapping(graphics, options.keyDown, new Rect(20, 20, 18, 18));
        drawMapping(graphics, options.keyRight, new Rect(40, 20, 18, 18));
        drawKey(graphics, Component.literal("LMB"), client.mouseHandler.isLeftPressed(), new Rect(0, 40, 28, 18));
        drawKey(graphics, Component.literal("RMB"), client.mouseHandler.isRightPressed(), new Rect(30, 40, 28, 18));
        drawMapping(graphics, options.keyJump, new Rect(0, 60, WIDTH, 12));
        graphics.pose().popMatrix();
    }

    private void drawMapping(GuiGraphicsExtractor graphics, KeyMapping mapping, Rect key) {
        drawKey(graphics, mapping.getTranslatedKeyMessage(), mapping.isDown(), key);
    }

    private void drawKey(GuiGraphicsExtractor graphics, Component label, boolean down, Rect key) {
        key.fill(graphics, down ? PRESSED : background());
        graphics.centeredText(Minecraft.getInstance().font, label, key.x() + key.width() / 2, key.y() + (key.height() - 8) / 2, 0xFFFFFFFF);
    }
}