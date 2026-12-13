package net.electricdog.relativehud;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class HudEditorScreen extends Screen {

    // temp vars for testing
    // gotta rejig this to a modular structure for all the different options

    private static final int DIM = 0xB0000000;
    private static final int OUTLINE = 0xFFFFFFFF;
    private static final int HOVER = 0x80FFFFFF;
    private static final int CLOSE_SIZE = 20;
    private static final int SNAP_DISTANCE = 5;
    private static final int CHECK_SIZE = 10;
    private static final String COLORFUL = "Colorful";

    private boolean selected;
    private boolean dragging;
    private int guideX = -1;
    private int guideY = -1;
    private double grabX;
    private double grabY;

    public HudEditorScreen() {
        super(Component.literal("Relative HUD Editor"));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        Component text = RelativeHudClient.text();

        if (text == null) {
            graphics.fill(0, 0, width, height, DIM);
            return;
        }

        int left = boxLeft(text);
        int top = boxTop();
        int right = left + RelativeHudClient.width(text);
        int bottom = top + RelativeHudClient.HEIGHT;

        graphics.fill(0, 0, width, top, DIM);
        graphics.fill(0, top, left, bottom, DIM);
        graphics.fill(right, top, width, bottom, DIM);
        graphics.fill(0, bottom, width, height, DIM);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        int closeLeft = closeLeft();
        int closeTop = RelativeHudClient.GRID;
        graphics.fill(closeLeft, closeTop, closeLeft + CLOSE_SIZE, closeTop + CLOSE_SIZE, RelativeHudClient.BACKGROUND);
        graphics.centeredText(font, "X", closeLeft + CLOSE_SIZE / 2, closeTop + (CLOSE_SIZE - font.lineHeight) / 2 + 1, OUTLINE);

        if (overClose(mouseX, mouseY)) {
            outline(graphics, closeLeft, closeTop, CLOSE_SIZE, CLOSE_SIZE, OUTLINE);
        }

        Component text = RelativeHudClient.text();

        if (guideX >= 0) {
            int lineX = Math.min(guideX, width - 1);
            graphics.fill(lineX, 0, lineX + 1, height, OUTLINE);
        }

        if (guideY >= 0) {
            int lineY = Math.min(guideY, height - 1);
            graphics.fill(0, lineY, width, lineY + 1, OUTLINE);
        }

        if (text != null && (selected || overBox(text, mouseX, mouseY))) {
            outline(graphics, boxLeft(text), boxTop(), RelativeHudClient.width(text), RelativeHudClient.HEIGHT, selected ? OUTLINE : HOVER);
        }

        if (text != null && selected && !dragging) {
            drawPanel(graphics, text, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (overClose(event.x(), event.y())) {
                onClose();
                return true;
            }

            Component text = RelativeHudClient.text();

            if (text != null && selected && overPanel(text, event.x(), event.y())) {
                RelativeHudClient.colorful = !RelativeHudClient.colorful;
                return true;
            }

            selected = text != null && overBox(text, event.x(), event.y());

            if (selected) {
                dragging = true;
                grabX = event.x() - boxLeft(text);
                grabY = event.y() - boxTop();
                return true;
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        Component text = RelativeHudClient.text();

        if (dragging && text != null) {
            move(text, event.x() - grabX, event.y() - grabY);
            return true;
        }

        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        guideX = -1;
        guideY = -1;
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        Component text = RelativeHudClient.text();
        int stepX = event.isLeft() ? -1 : event.isRight() ? 1 : 0;
        int stepY = event.isUp() ? -1 : event.isDown() ? 1 : 0;

        if (selected && text != null && (stepX != 0 || stepY != 0)) {
            RelativeHudClient.x = RelativeHudClient.clamp(boxLeft(text) + stepX, width - RelativeHudClient.width(text));
            RelativeHudClient.y = RelativeHudClient.clamp(boxTop() + stepY, height - RelativeHudClient.HEIGHT);
            return true;
        }

        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void move(Component text, double newX, double newY) {
        int boxWidth = RelativeHudClient.width(text);
        guideX = findGuide(newX, boxWidth, width);
        guideY = findGuide(newY, RelativeHudClient.HEIGHT, height);
        RelativeHudClient.x = position(newX, boxWidth, width, guideX);
        RelativeHudClient.y = position(newY, RelativeHudClient.HEIGHT, height, guideY);
    }

    private int findGuide(double raw, int size, int screenSize) {
        int best = -1;
        double bestDistance = SNAP_DISTANCE;

        for (int guide : new int[]{0, screenSize / 2, screenSize}) {
            for (int offset : new int[]{0, size / 2, size}) {
                int target = guide - offset;
                double distance = Math.abs(raw - target);

                if (target >= 0 && target <= screenSize - size && distance <= bestDistance) {
                    best = guide;
                    bestDistance = distance;
                }
            }
        }

        return best;
    }

    private int position(double raw, int size, int screenSize, int guide) {
        if (guide < 0) {
            return RelativeHudClient.clamp((int) Math.round(raw / RelativeHudClient.GRID) * RelativeHudClient.GRID, screenSize - size);
        }

        int best = guide;

        for (int offset : new int[]{0, size / 2, size}) {
            int target = guide - offset;

            if (target >= 0 && target <= screenSize - size && Math.abs(raw - target) < Math.abs(raw - best)) {
                best = target;
            }
        }

        return RelativeHudClient.clamp(best, screenSize - size);
    }

    private int boxLeft(Component text) {
        return RelativeHudClient.clamp(RelativeHudClient.x, width - RelativeHudClient.width(text));
    }

    private int boxTop() {
        return RelativeHudClient.clamp(RelativeHudClient.y, height - RelativeHudClient.HEIGHT);
    }

    // there gotta b an easier way for allthis

    private void drawPanel(GuiGraphicsExtractor graphics, Component text, int mouseX, int mouseY) {
        int left = panelLeft(text);
        int top = panelTop(text);
        int checkLeft = left + 5;
        int checkTop = top + (RelativeHudClient.HEIGHT - CHECK_SIZE) / 2;

        graphics.fill(left, top, left + panelWidth(), top + RelativeHudClient.HEIGHT, RelativeHudClient.BACKGROUND);
        outline(graphics, checkLeft, checkTop, CHECK_SIZE, CHECK_SIZE, overPanel(text, mouseX, mouseY) ? OUTLINE : HOVER);

        if (RelativeHudClient.colorful) {
            graphics.fill(checkLeft + 3, checkTop + 3, checkLeft + CHECK_SIZE - 3, checkTop + CHECK_SIZE - 3, OUTLINE);
        }

        graphics.text(font, COLORFUL, checkLeft + CHECK_SIZE + 5, top + (RelativeHudClient.HEIGHT - font.lineHeight) / 2 + 1, OUTLINE);
    }

    private int panelWidth() {
        return font.width(COLORFUL) + CHECK_SIZE + 15;
    }

    private int panelLeft(Component text) {
        int right = boxLeft(text) + RelativeHudClient.width(text) + RelativeHudClient.GRID;
        int left = boxLeft(text) - panelWidth() - RelativeHudClient.GRID;

        if (right + panelWidth() <= width) {
            return right;
        }

        return left >= 0 ? left : RelativeHudClient.clamp(boxLeft(text), width - panelWidth());
    }

    private int panelTop(Component text) {
        boolean fitsRight = boxLeft(text) + RelativeHudClient.width(text) + RelativeHudClient.GRID + panelWidth() <= width;
        boolean fitsLeft = boxLeft(text) - panelWidth() - RelativeHudClient.GRID >= 0;

        if (fitsRight || fitsLeft) {
            return boxTop();
        }

        int below = boxTop() + RelativeHudClient.HEIGHT + RelativeHudClient.GRID;
        return below + RelativeHudClient.HEIGHT <= height ? below : boxTop() - RelativeHudClient.HEIGHT - RelativeHudClient.GRID;
    }

    private boolean overPanel(Component text, double mouseX, double mouseY) {
        int left = panelLeft(text);
        int top = panelTop(text);
        return mouseX >= left && mouseX < left + panelWidth() && mouseY >= top && mouseY < top + RelativeHudClient.HEIGHT;
    }

    private int closeLeft() {
        return width - CLOSE_SIZE - RelativeHudClient.GRID;
    }

    private boolean overBox(Component text, double mouseX, double mouseY) {
        int left = boxLeft(text);
        int top = boxTop();
        return mouseX >= left && mouseX < left + RelativeHudClient.width(text) && mouseY >= top && mouseY < top + RelativeHudClient.HEIGHT;
    }

    private boolean overClose(double mouseX, double mouseY) {
        return mouseX >= closeLeft() && mouseX < closeLeft() + CLOSE_SIZE && mouseY >= RelativeHudClient.GRID && mouseY < RelativeHudClient.GRID + CLOSE_SIZE;
    }

    private void outline(GuiGraphicsExtractor graphics, int left, int top, int boxWidth, int boxHeight, int color) {
        graphics.fill(left, top, left + boxWidth, top + 1, color);
        graphics.fill(left, top + boxHeight - 1, left + boxWidth, top + boxHeight, color);
        graphics.fill(left, top, left + 1, top + boxHeight, color);
        graphics.fill(left + boxWidth - 1, top, left + boxWidth, top + boxHeight, color);
    }
}