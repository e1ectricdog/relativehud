package net.electricdog.relativehud.editor;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.electricdog.relativehud.RelativeHudClient;
import net.electricdog.relativehud.hud.Hud;
import net.electricdog.relativehud.hud.Layouts;
import net.electricdog.relativehud.hud.Rect;
import net.electricdog.relativehud.slide.Control;
import net.electricdog.relativehud.slide.Slide;
import net.electricdog.relativehud.slide.SlideType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class HudEditorScreen extends Screen {
    private static final int DIM = 0xB0000000;
    private static final int BOX = 0x90000000;
    private static final int OUTLINE = 0xFFFFFFFF;
    private static final int HOVER = 0x80FFFFFF;
    private static final int GRID = 5;
    private static final int SNAP_DISTANCE = 5;
    private static final int DRAG_THRESHOLD = 2;
    private static final int CHECK_SIZE = 10;
    private static final int MENU_ROW_HEIGHT = 12;
    private static final int TITLE_HEIGHT = 18;
    private static final long HOVER_OPEN_NANOS = 300_000_000L;
    private static final int PANEL_WIDTH = 140;
    private static final int PANEL_PADDING = 3;
    private static final String ADD_LAYOUT = "+ Add Layout";
    private static final int MENU_BACKGROUND = 0xF0000000;
    private static final String[] PERFORMANCE_NAMES = {"Bad", "Unkind", "Average", "Excellent"};

    private final Hud hud = RelativeHudClient.HUD;
    private final Layouts layouts = RelativeHudClient.layouts;
    private Slide selectedSlide;
    private Slide draggingSlide;
    private Slide titledSlide;
    private EditBox titleBox;
    private final Map<String, Slide.ColorTarget> targets = new HashMap<>();
    private Control.Header heldColor;
    private Slide hoveredSlide;
    private boolean carrying;
    private long hoveredSince;
    private int carriedColor;
    private Control.Slider activeSlider;
    private Rect dragTrack;
    private String expanded;
    private boolean selected;
    private boolean wasSelected;
    private boolean pressed;
    private boolean moved;
    private boolean adding;
    private boolean choosing;
    private String deleting;
    private int scroll;
    private double pressX;
    private double pressY;
    private double grabX;
    private double grabY;
    private int guideX = -1;
    private int guideY = -1;

    // re going over this and and i'm sure ive duplicated and classified

    public HudEditorScreen() {
        super(Component.literal("Relative HUD Editor"));
    }

    @Override
    protected void init() {
        scroll = 0;
        titleBox = new EditBox(font, 0, 0, PANEL_WIDTH - 12, 14, Component.literal("Title"));
        titleBox.setMaxLength(64);
        titledSlide = null;
        setFocused(null);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        Rect bounds = bounds();

        if (bounds == null) {
            graphics.fill(0, 0, width, height, DIM);
            return;
        }

        graphics.fill(0, 0, width, bounds.y(), DIM);
        graphics.fill(0, bounds.y(), bounds.x(), bounds.bottom(), DIM);
        graphics.fill(bounds.right(), bounds.y(), width, bounds.bottom(), DIM);
        graphics.fill(0, bounds.bottom(), width, height, DIM);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        drawButton(graphics, closeButton(), "X", mouseX, mouseY);
        drawButton(graphics, layoutButton(), layoutLabel(), mouseX, mouseY);

        if (carrying) {
            openHovered(mouseX, mouseY);
        }

        boolean blocked = choosing || deleting != null;
        drawEditor(graphics, blocked ? -1 : mouseX, blocked ? -1 : mouseY);

        if (deleting != null) {
            drawConfirm(graphics, mouseX, mouseY);
        } else if (choosing) {
            drawLayouts(graphics, mouseX, mouseY);
        }

        if (carrying) {
            Rect swatch = new Rect(mouseX - CHECK_SIZE / 2, mouseY - CHECK_SIZE / 2, CHECK_SIZE, CHECK_SIZE);
            graphics.fill(swatch.x(), swatch.y(), swatch.right(), swatch.bottom(), 0xFF000000 | carriedColor);
            swatch.outline(graphics, OUTLINE);
        }
    }

    private void drawEditor(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (guideX >= 0) {
            int lineX = Math.min(guideX, width - 1);
            graphics.fill(lineX, 0, lineX + 1, height, OUTLINE);
        }

        if (guideY >= 0) {
            int lineY = Math.min(guideY, height - 1);
            graphics.fill(0, lineY, width, lineY + 1, OUTLINE);
        }

        Rect bounds = bounds();

        if (bounds == null) {
            return;
        }

        boolean overPanel = selected && panel(bounds).contains(mouseX, mouseY);

        if (selected || bounds.contains(mouseX, mouseY)) {
            bounds.outline(graphics, selected ? OUTLINE : HOVER);
        }

        if (selected) {
            List<Slide> slides = hud.visibleSlides();

            for (int index = 0; index < slides.size(); index++) {
                Rect slide = hud.slideBounds(bounds, index);

                if (slides.get(index) == selectedSlide || (moved && slides.get(index) == draggingSlide)) {
                    slide.outline(graphics, OUTLINE);
                } else if (!overPanel && !moved && slide.contains(mouseX, mouseY)) {
                    slide.outline(graphics, HOVER);
                }
            }
        }

        if (selected && hud.editing && !moved && !overPanel) {
            Rect control = editControlAt(bounds, mouseX, mouseY);

            if (control != null) {
                control.outline(graphics, OUTLINE);
            }
        }

        if (selected && !moved) {
            drawPanel(graphics, panel(bounds), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }

        setFocused(null);

        if (deleting != null) {
            clickConfirm(event.x(), event.y());
            return true;
        }

        if (closeButton().contains(event.x(), event.y())) {
            onClose();
            return true;
        }

        if (layoutButton().contains(event.x(), event.y())) {
            choosing = !choosing;
            adding = false;
            scroll = 0;
            return true;
        }

        if (choosing) {
            clickLayouts(event.x(), event.y());
            return true;
        }

        Rect bounds = bounds();

        if (bounds != null && selected && panel(bounds).contains(event.x(), event.y())) {
            if (titleHeight() > 0 && titleBox.isMouseOver(event.x(), event.y())) {
                setFocused(titleBox);
                titleBox.mouseClicked(event, doubleClick);
            } else {
                clickPanel(panel(bounds), event.x(), event.y());
            }

            return true;
        }

        if (bounds != null && hud.editing) {
            Rect control = editControlAt(bounds, event.x(), event.y());

            if (control != null) {
                if (control.equals(hud.addBounds(bounds))) {
                    adding = !adding;
                    selectedSlide = null;
                    expanded = null;
                }

                List<Slide> visible = hud.visibleSlides();

                for (int index = 0; index < visible.size(); index++) {
                    if (visible.size() > 1 && control.equals(hud.deleteBounds(bounds, index))) {
                        Slide removed = visible.get(index);
                        hud.remove(removed);

                        if (removed == selectedSlide) {
                            selectedSlide = null;
                            expanded = null;
                        }

                        break;
                    }
                }

                return true;
            }
        }

        adding = false;

        if (bounds != null && bounds.contains(event.x(), event.y())) {
            wasSelected = selected;
            selected = true;
            pressed = true;
            pressX = event.x();
            pressY = event.y();
            grabX = event.x() - bounds.x();
            grabY = event.y() - bounds.y();
            draggingSlide = hud.editing ? slideAt(bounds, event.x(), event.y()) : null;
            return true;
        }

        selected = false;
        selectedSlide = null;
        expanded = null;
        hud.editing = false;
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (heldColor != null) {
            carrying = carrying || Math.hypot(event.x() - pressX, event.y() - pressY) > DRAG_THRESHOLD;
            return true;
        }

        if (activeSlider != null) {
            setSlider(activeSlider, dragTrack, event.x());
            return true;
        }

        Rect bounds = bounds();

        if (bounds == null) {
            return false;
        }

        if (pressed && draggingSlide != null && (moved || Math.hypot(event.x() - pressX, event.y() - pressY) > DRAG_THRESHOLD)) {
            moved = true;
            hud.moveTo(draggingSlide, (int) Math.floor((event.y() - bounds.y() - Hud.PADDING) / hud.slideHeight()));
            return true;
        }

        if (pressed && !hud.editing && (moved || Math.hypot(event.x() - pressX, event.y() - pressY) > DRAG_THRESHOLD)) {
            moved = true;
            move(bounds, event.x() - grabX, event.y() - grabY);
            return true;
        }

        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (heldColor != null) {
            if (carrying) {
                dropColor(event.x(), event.y());
            } else {
                heldColor.action().run();
            }

            releaseColor();
        }

        Rect bounds = bounds();

        if (pressed && !moved && bounds != null) {
            Slide clicked = slideAt(bounds, event.x(), event.y());
            Slide next = wasSelected && clicked != selectedSlide ? clicked : null;

            if (next != selectedSlide) {
                expanded = null;
            }

            selectedSlide = next;
        }

        pressed = false;
        moved = false;
        draggingSlide = null;
        activeSlider = null;
        dragTrack = null;
        guideX = -1;
        guideY = -1;
        layouts.save();
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (choosing || deleting != null) {
            if (event.isEscape()) {
                if (deleting != null) {
                    deleting = null;
                } else {
                    choosing = false;
                }
            }

            return true;
        }

        if (event.key() == InputConstants.KEY_Z && event.hasControlDown()) {
            if (!pressed && activeSlider == null && heldColor == null) {
                travel(event.hasShiftDown());
            }

            return true;
        }

        if (carrying && event.isEscape()) {
            releaseColor();
            return true;
        }

        if (getFocused() == titleBox) {
            if (event.isEscape() || event.key() == InputConstants.KEY_RETURN) {
                setFocused(null);
            } else {
                super.keyPressed(event);
            }

            return true;
        }

        Rect bounds = bounds();
        int stepX = event.isLeft() ? -1 : event.isRight() ? 1 : 0;
        int stepY = event.isUp() ? -1 : event.isDown() ? 1 : 0;

        if (selected && bounds != null && (stepX != 0 || stepY != 0)) {
            hud.x = Hud.clamp(bounds.x() + stepX, width - bounds.width());
            hud.y = Hud.clamp(bounds.y() + stepY, height - bounds.height());
            layouts.save();
            return true;
        }

        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        adding = false;
        choosing = false;
        deleting = null;
        releaseColor();
        setFocused(null);
        hud.editing = false;
        layouts.save();
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private Rect bounds() {
        return hud.bounds(width, height);
    }

    private Rect closeButton() {
        return new Rect(width - 25, 5, 20, 20);
    }

    private Rect layoutButton() {
        int buttonWidth = font.width(layoutLabel()) + 16;
        return new Rect((width - buttonWidth) / 2, 5, buttonWidth, 20);
    }

    private String layoutLabel() {
        return layouts.current() + " \u25BC";
    }

    private int shownLayouts() {
        int space = height - layoutButton().bottom() - 8 - MENU_ROW_HEIGHT;
        return Math.min(layouts.names().size(), Math.max(1, space / MENU_ROW_HEIGHT));
    }

    private Rect layoutMenu() {
        Rect button = layoutButton();
        int menuWidth = Math.max(button.width(), 100);
        return new Rect((width - menuWidth) / 2, button.bottom() + 2, menuWidth, (shownLayouts() + 1) * MENU_ROW_HEIGHT + 4);
    }

    private Rect layoutDelete(Rect row) {
        return new Rect(row.right() - Hud.DELETE_WIDTH, row.y(), Hud.DELETE_WIDTH, row.height());
    }

    private void drawLayouts(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Rect menu = layoutMenu();
        List<String> names = layouts.names();
        int shown = shownLayouts();
        menu.fill(graphics, MENU_BACKGROUND);

        for (int index = 0; index < shown; index++) {
            String name = names.get(scroll + index);
            Rect row = menuRow(menu, index);
            Rect delete = layoutDelete(row);
            boolean deletable = names.size() > 1;

            if (deletable && delete.contains(mouseX, mouseY)) {
                delete.outline(graphics, OUTLINE);
            } else if (row.contains(mouseX, mouseY)) {
                row.outline(graphics, OUTLINE);
            } else if (name.equals(layouts.current())) {
                row.outline(graphics, HOVER);
            }

            graphics.text(font, name, row.x() + 4, row.y() + 2, OUTLINE);

            if (deletable) {
                hud.drawDelete(graphics, delete);
            }
        }

        Rect add = menuRow(menu, shown);

        if (add.contains(mouseX, mouseY)) {
            add.outline(graphics, OUTLINE);
        }

        graphics.centeredText(font, ADD_LAYOUT, add.x() + add.width() / 2, add.y() + 2, 0xFF55FF55);
    }

    private void clickLayouts(double mouseX, double mouseY) {
        Rect menu = layoutMenu();
        List<String> names = layouts.names();
        int shown = shownLayouts();

        if (menuRow(menu, shown).contains(mouseX, mouseY)) {
            layouts.add();
            clearSelection();
            choosing = false;
            return;
        }

        for (int index = 0; index < shown; index++) {
            String name = names.get(scroll + index);
            Rect row = menuRow(menu, index);

            if (names.size() > 1 && layoutDelete(row).contains(mouseX, mouseY)) {
                deleting = name;
                return;
            }

            if (row.contains(mouseX, mouseY)) {
                layouts.select(name);
                clearSelection();
                choosing = false;
                return;
            }
        }

        if (!menu.contains(mouseX, mouseY)) {
            choosing = false;
        }
    }

    private void clearSelection() {
        selected = false;
        selectedSlide = null;
        expanded = null;
        adding = false;
        hud.editing = false;
    }

    private Rect confirmBox() {
        return new Rect((width - 160) / 2, (height - 52) / 2, 160, 52);
    }

    private Rect confirmButton(Rect box) {
        return new Rect(box.x() + 6, box.y() + 26, 72, 20);
    }

    private Rect cancelButton(Rect box) {
        return new Rect(box.right() - 78, box.y() + 26, 72, 20);
    }

    private void drawConfirm(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Rect box = confirmBox();
        graphics.fill(0, 0, width, height, DIM);
        box.fill(graphics, MENU_BACKGROUND);
        graphics.centeredText(font, "Delete " + deleting + "?", box.x() + box.width() / 2, box.y() + 9, OUTLINE);
        drawButton(graphics, confirmButton(box), "Delete", mouseX, mouseY);
        drawButton(graphics, cancelButton(box), "Cancel", mouseX, mouseY);
    }

    private void clickConfirm(double mouseX, double mouseY) {
        Rect box = confirmBox();

        if (confirmButton(box).contains(mouseX, mouseY)) {
            if (deleting.equals(layouts.current())) {
                clearSelection();
            }

            layouts.delete(deleting);
            scroll = Math.clamp(scroll, 0, layouts.names().size() - shownLayouts());
            deleting = null;
        } else if (cancelButton(box).contains(mouseX, mouseY)) {
            deleting = null;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (choosing && deleting == null) {
            scroll = Math.clamp(scroll - (int) Math.signum(scrollY), 0, layouts.names().size() - shownLayouts());
            return true;
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private Slide slideAt(Rect bounds, double mouseX, double mouseY) {
        List<Slide> slides = hud.visibleSlides();

        for (int index = 0; index < slides.size(); index++) {
            if (hud.slideBounds(bounds, index).contains(mouseX, mouseY)) {
                return slides.get(index);
            }
        }

        return null;
    }

    private Rect editControlAt(Rect bounds, double mouseX, double mouseY) {
        for (int index = 0; index < hud.visibleSlides().size(); index++) {
            Rect delete = hud.deleteBounds(bounds, index);

            if (delete.contains(mouseX, mouseY)) {
                return delete;
            }
        }

        Rect add = hud.addBounds(bounds);
        return add.contains(mouseX, mouseY) ? add : null;
    }

    private List<Control> controls() {
        List<Control> list = new ArrayList<>();

        if (adding) {
            return list;
        }

        if (selectedSlide == null) {
            list.add(new Control.Slider("Transparency", () -> hud.transparency, value -> hud.transparency = (float) value, value -> Math.round(value * 100) + "%"));
            list.add(new Control.Slider("Text size", () -> (hud.scale - Hud.MIN_SCALE) / (Hud.MAX_SCALE - Hud.MIN_SCALE), value -> hud.scale = Math.round((Hud.MIN_SCALE + value * (Hud.MAX_SCALE - Hud.MIN_SCALE)) * 20) / 20F, value -> Math.round((Hud.MIN_SCALE + value * (Hud.MAX_SCALE - Hud.MIN_SCALE)) * 20) * 5 + "%"));
            list.add(new Control.Button(() -> "Align: " + hud.align.label, () -> hud.align = hud.align.next()));
            list.add(new Control.Button(() -> hud.editing ? "Stop editing" : "Edit", () -> {
                hud.editing = !hud.editing;
                adding = false;
            }));

            return list;
        }

        for (Slide.ColorTarget target : selectedSlide.colors()) {
            addColor(list, target);
        }

        list.addAll(selectedSlide.options());

        if (selectedSlide.rated()) {
            for (int index = 0; index < PERFORMANCE_NAMES.length; index++) {
                int slot = index;
                addColor(list, new Slide.ColorTarget(PERFORMANCE_NAMES[slot], () -> hud.performanceColors[slot], value -> hud.performanceColors[slot] = value));
            }
        }

        list.add(new Control.Check("Gradient", () -> selectedSlide.style().gradient, () -> selectedSlide.style().gradient = !selectedSlide.style().gradient));
        list.add(new Control.Check("Extend past group", () -> selectedSlide.style().extend, () -> selectedSlide.style().extend = !selectedSlide.style().extend));
        return list;
    }

    private void addColor(List<Control> list, Slide.ColorTarget target) {
        boolean open = target.name().equals(expanded);
        String label = target.name() + (open ? " -" : " +");
        targets.put(label, target);
        list.add(new Control.Header(label, target.get(), () -> expanded = open ? null : target.name()));

        if (open) {
            addChannel(list, target, "Red", 16);
            addChannel(list, target, "Green", 8);
            addChannel(list, target, "Blue", 0);
        }
    }

    private void addChannel(List<Control> list, Slide.ColorTarget target, String name, int shift) {
        list.add(new Control.Slider(name, () -> ((target.get().getAsInt() >> shift) & 255) / 255.0, value -> target.set().accept((target.get().getAsInt() & ~(255 << shift)) | ((int) Math.round(value * 255) << shift)), value -> String.valueOf(Math.round(value * 255))));
    }

    private void travel(boolean forward) {
        SlideType type = hud.typeOf(selectedSlide);

        if (forward) {
            layouts.redo();
        } else {
            layouts.undo();
        }

        selectedSlide = hud.slide(type);

        if (type != null && selectedSlide == null) {
            expanded = null;
            setFocused(null);
        }
    }

    private void openHovered(int mouseX, int mouseY) {
        Rect bounds = bounds();
        Slide hovered = bounds == null || panel(bounds).contains(mouseX, mouseY) ? null : slideAt(bounds, mouseX, mouseY);

        if (hovered != hoveredSlide) {
            hoveredSlide = hovered;
            hoveredSince = System.nanoTime();
        }

        if (hovered != null && hovered != selectedSlide && System.nanoTime() - hoveredSince >= HOVER_OPEN_NANOS) {
            selectedSlide = hovered;
            expanded = null;
        }
    }

    private void dropColor(double mouseX, double mouseY) {
        Rect bounds = bounds();

        if (bounds == null || !selected || !panel(bounds).contains(mouseX, mouseY)) {
            return;
        }

        List<Control> controls = controls();
        int index = controlAt(panel(bounds), controls, mouseY);

        if (index >= 0 && controls.get(index) instanceof Control.Header header) {
            targets.get(header.name()).set().accept(carriedColor);
        }
    }

    private void releaseColor() {
        heldColor = null;
        hoveredSlide = null;
        carrying = false;
    }

    private int controlsHeight(List<Control> controls) {
        int total = PANEL_PADDING * 2 + titleHeight();

        for (Control control : controls) {
            total += control.height();
        }

        return total;
    }

    private int controlTop(Rect panel, List<Control> controls, int index) {
        int top = panel.y() + PANEL_PADDING + titleHeight();

        for (int row = 0; row < index; row++) {
            top += controls.get(row).height();
        }

        return top;
    }

    private int controlAt(Rect panel, List<Control> controls, double mouseY) {
        for (int index = 0; index < controls.size(); index++) {
            int top = controlTop(panel, controls, index);

            if (mouseY >= top && mouseY < top + controls.get(index).height()) {
                return index;
            }
        }

        return -1;
    }

    private Rect panel(Rect bounds) {
        int panelWidth = PANEL_WIDTH;
        int panelHeight = adding ? Math.max(1, hud.availableTypes().size()) * MENU_ROW_HEIGHT + 4 : controlsHeight(controls());
        int right = bounds.right() + GRID;
        int left = bounds.x() - panelWidth - GRID;

        if (right + panelWidth <= width) {
            return new Rect(right, Hud.clamp(bounds.y(), height - panelHeight), panelWidth, panelHeight);
        }

        if (left >= 0) {
            return new Rect(left, Hud.clamp(bounds.y(), height - panelHeight), panelWidth, panelHeight);
        }

        int below = bounds.bottom() + GRID;
        int top = below + panelHeight <= height ? below : bounds.y() - panelHeight - GRID;
        return new Rect(Hud.clamp(bounds.x(), width - panelWidth), top, panelWidth, panelHeight);
    }

    private int titleHeight() {
        return !adding && selectedSlide != null && selectedSlide.titled() && !selectedSlide.style().originalTitle.isEmpty() ? TITLE_HEIGHT : 0;
    }

    private void drawTitleBox(GuiGraphicsExtractor graphics, Rect panel, int mouseX, int mouseY) {
        if (titledSlide != selectedSlide) {
            Slide target = selectedSlide;
            titleBox.setResponder(value -> {});
            titleBox.setValue(target.style().title);
            titleBox.setResponder(value -> target.style().title = value);
            titledSlide = target;
        }

        titleBox.setHint(Component.literal(selectedSlide.style().originalTitle));
        titleBox.setX(panel.x() + 6);
        titleBox.setY(panel.y() + PANEL_PADDING + 1);
        titleBox.extractRenderState(graphics, mouseX, mouseY, 0);
    }

    private Rect sliderTrack(Rect row) {
        return new Rect(row.x() + 6, row.y() + 14, row.width() - 12, 8);
    }

    private void drawButton(GuiGraphicsExtractor graphics, Rect button, String label, int mouseX, int mouseY) {
        button.fill(graphics, BOX);
        graphics.centeredText(font, label, button.x() + button.width() / 2, button.y() + (button.height() - font.lineHeight) / 2 + 1, OUTLINE);

        if (button.contains(mouseX, mouseY)) {
            button.outline(graphics, OUTLINE);
        }
    }

    private void drawPanel(GuiGraphicsExtractor graphics, Rect panel, int mouseX, int mouseY) {
        panel.fill(graphics, BOX);

        if (adding) {
            drawMenu(graphics, panel, mouseX, mouseY);
            return;
        }

        if (titleHeight() > 0) {
            drawTitleBox(graphics, panel, mouseX, mouseY);
        }

        List<Control> controls = controls();

        for (int index = 0; index < controls.size(); index++) {
            Rect row = new Rect(panel.x(), controlTop(panel, controls, index), panel.width(), controls.get(index).height());

            switch (controls.get(index)) {
                case Control.Check check -> {
                    Rect box = new Rect(row.x() + 6, row.y() + (row.height() - CHECK_SIZE) / 2, CHECK_SIZE, CHECK_SIZE);
                    box.outline(graphics, row.contains(mouseX, mouseY) ? OUTLINE : HOVER);

                    if (check.enabled().getAsBoolean()) {
                        graphics.fill(box.x() + 3, box.y() + 3, box.right() - 3, box.bottom() - 3, OUTLINE);
                    }

                    graphics.text(font, check.name(), box.right() + 5, row.y() + (row.height() - font.lineHeight) / 2 + 1, OUTLINE);
                }
                case Control.Button button -> drawButton(graphics, new Rect(row.x() + 6, row.y() + 2, row.width() - 12, row.height() - 4), button.label().get(), mouseX, mouseY);
                case Control.Header header -> {
                    Rect swatch = new Rect(row.x() + 6, row.y() + (row.height() - CHECK_SIZE) / 2, CHECK_SIZE, CHECK_SIZE);
                    graphics.fill(swatch.x(), swatch.y(), swatch.right(), swatch.bottom(), 0xFF000000 | header.color().getAsInt());
                    swatch.outline(graphics, row.contains(mouseX, mouseY) ? OUTLINE : HOVER);
                    graphics.text(font, header.name(), swatch.right() + 5, row.y() + (row.height() - font.lineHeight) / 2 + 1, OUTLINE);
                }
                case Control.Slider slider -> {
                    Rect track = sliderTrack(row);
                    double value = slider.get().getAsDouble();
                    int knobX = track.x() + (int) Math.round(value * (track.width() - 4));
                    graphics.text(font, slider.name() + ": " + slider.format().apply(value), row.x() + 6, row.y() + 3, OUTLINE);
                    graphics.fill(track.x(), track.y() + 3, track.right(), track.y() + 5, HOVER);
                    graphics.fill(knobX, track.y(), knobX + 4, track.bottom(), OUTLINE);
                }
            }
        }
    }

    private void drawMenu(GuiGraphicsExtractor graphics, Rect panel, int mouseX, int mouseY) {
        List<SlideType> types = hud.availableTypes();

        if (types.isEmpty()) {
            graphics.text(font, "All added", panel.x() + 6, panel.y() + 4, HOVER);
        }

        for (int index = 0; index < types.size(); index++) {
            Rect row = menuRow(panel, index);

            if (row.contains(mouseX, mouseY)) {
                row.outline(graphics, OUTLINE);
            }

            graphics.text(font, types.get(index).title(), row.x() + 4, row.y() + 2, OUTLINE);
        }
    }

    private Rect menuRow(Rect panel, int index) {
        return new Rect(panel.x() + 2, panel.y() + 2 + index * MENU_ROW_HEIGHT, panel.width() - 4, MENU_ROW_HEIGHT);
    }

    private void clickPanel(Rect panel, double mouseX, double mouseY) {
        if (adding) {
            List<SlideType> types = hud.availableTypes();

            for (int index = 0; index < types.size(); index++) {
                if (menuRow(panel, index).contains(mouseX, mouseY)) {
                    hud.add(types.get(index));
                    adding = false;
                }
            }

            return;
        }

        List<Control> controls = controls();
        int index = controlAt(panel, controls, mouseY);

        if (index < 0) {
            return;
        }

        switch (controls.get(index)) {
            case Control.Check check -> check.flip().run();
            case Control.Button button -> button.action().run();
            case Control.Header header -> {
                heldColor = header;
                carriedColor = header.color().getAsInt();
                pressX = mouseX;
                pressY = mouseY;
            }
            case Control.Slider slider -> {
                activeSlider = slider;
                dragTrack = sliderTrack(new Rect(panel.x(), controlTop(panel, controls, index), panel.width(), slider.height()));
                setSlider(slider, dragTrack, mouseX);
            }
        }
    }

    private void setSlider(Control.Slider slider, Rect track, double mouseX) {
        slider.set().accept(Math.clamp((mouseX - track.x() - 2) / (track.width() - 4), 0.0, 1.0));
    }

    private void move(Rect bounds, double newX, double newY) {
        guideX = findGuide(newX, bounds.width(), width);
        guideY = findGuide(newY, bounds.height(), height);
        hud.x = position(newX, bounds.width(), width, guideX);
        hud.y = position(newY, bounds.height(), height, guideY);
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
            return Hud.clamp((int) Math.round(raw / GRID) * GRID, screenSize - size);
        }

        int best = guide;

        for (int offset : new int[]{0, size / 2, size}) {
            int target = guide - offset;

            if (target >= 0 && target <= screenSize - size && Math.abs(raw - target) < Math.abs(raw - best)) {
                best = target;
            }
        }

        return Hud.clamp(best, screenSize - size);
    }
}