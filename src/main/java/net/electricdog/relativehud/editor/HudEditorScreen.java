package net.electricdog.relativehud.editor;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import net.electricdog.relativehud.RelativeHudClient;
import net.electricdog.relativehud.hud.GearWidget;
import net.electricdog.relativehud.hud.ImageWidget;
import net.electricdog.relativehud.hud.Images;
import net.electricdog.relativehud.hud.Hud;
import net.electricdog.relativehud.hud.Layouts;
import net.electricdog.relativehud.hud.Rect;
import net.electricdog.relativehud.hud.TextWidget;
import net.electricdog.relativehud.hud.Widget;
import net.electricdog.relativehud.hud.WidgetType;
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
    private static final String ADD_WIDGET = "+ Add Widget";
    private static final String NO_WIDGETS = "Right click to add a widget";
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
    private Object hoveredTarget;
    private boolean carrying;
    private long hoveredSince;
    private int carriedColor;
    private Control.Slider activeSlider;
    private Rect dragTrack;
    private String expanded;
    private boolean wasSelected;
    private boolean pressed;
    private boolean moved;
    private boolean adding;
    private boolean choosing;
    private String deleting;
    private Rect contextMenu;
    private List<MenuItem> menuItems = List.of();
    private Widget selectedWidget;
    private int scroll;
    private double pressX;
    private double pressY;
    private double grabX;
    private double grabY;
    private int guideX = -1;
    private int guideY = -1;

    private record MenuItem(String label, int color, Runnable action) {
    }

    // re going over this and and i'm sure ive duplicated and classified

    public HudEditorScreen() {
        super(Component.literal("Relative HUD Editor"));
    }

    @Override
    protected void init() {
        hud.preview = true;
        scroll = 0;
        titleBox = new EditBox(font, 0, 0, PANEL_WIDTH - 12, 14, Component.literal("Title"));
        titleBox.setMaxLength(64);
        titledSlide = null;
        contextMenu = null;
        setFocused(null);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        List<Rect> boxes = hud.widgets.stream().map(widget -> widget.bounds(width, height)).filter(box -> box != null).sorted((first, second) -> Integer.compare(first.x(), second.x())).toList();
        TreeSet<Integer> edges = new TreeSet<>(List.of(0, height));

        for (Rect box : boxes) {
            edges.add(box.y());
            edges.add(box.bottom());
        }

        int top = 0;

        for (int bottom : edges.tailSet(0, false)) {
            int left = 0;

            for (Rect box : boxes) {
                if (box.y() <= top && box.bottom() >= bottom) {
                    if (box.x() > left) {
                        graphics.fill(left, top, box.x(), bottom, DIM);
                    }

                    left = Math.max(left, box.right());
                }
            }

            if (left < width) {
                graphics.fill(left, top, width, bottom, DIM);
            }

            top = bottom;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        drawButton(graphics, closeButton(), "X", mouseX, mouseY);
        drawButton(graphics, layoutButton(), layoutLabel(), mouseX, mouseY);

        if (carrying) {
            openHovered(mouseX, mouseY);
        }

        boolean blocked = choosing || deleting != null || contextMenu != null;
        drawEditor(graphics, blocked ? -1 : mouseX, blocked ? -1 : mouseY);

        if (deleting != null) {
            drawConfirm(graphics, mouseX, mouseY);
        } else if (choosing) {
            drawLayouts(graphics, mouseX, mouseY);
        }

        if (contextMenu != null) {
            drawContextMenu(graphics, mouseX, mouseY);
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

        if (hud.widgets.isEmpty()) {
            graphics.centeredText(font, NO_WIDGETS, width / 2, (height - font.lineHeight) / 2, HOVER);
        }

        Rect bounds = bounds();
        boolean overPanel = bounds != null && panel(bounds).contains(mouseX, mouseY);
        Widget hovered = widgetAt(mouseX, mouseY);

        if (hovered != null && hovered != selectedWidget && !overPanel && !pressed) {
            hovered.bounds(width, height).outline(graphics, HOVER);
        }

        if (bounds == null) {
            return;
        }

        bounds.outline(graphics, OUTLINE);
        TextWidget text = text();

        if (text != null) {
            List<Slide> slides = text.visibleSlides();

            for (int index = 0; index < slides.size(); index++) {
                Rect slide = text.slideBounds(bounds, index);

                if (slides.get(index) == selectedSlide || (moved && slides.get(index) == draggingSlide)) {
                    slide.outline(graphics, OUTLINE);
                } else if (!overPanel && !moved && slide.contains(mouseX, mouseY)) {
                    slide.outline(graphics, HOVER);
                }
            }
        }

        if (editing() && !moved && !overPanel) {
            Rect control = editControlAt(bounds, mouseX, mouseY);

            if (control != null) {
                control.outline(graphics, OUTLINE);
            }
        }

        if (!moved) {
            drawPanel(graphics, panel(bounds), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && deleting == null && heldColor == null && activeSlider == null && !pressed) {
            Rect area = bounds();

            if (area == null || !panel(area).contains(event.x(), event.y())) {
                openContextMenu(event.x(), event.y());
            }

            return true;
        }

        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }

        setFocused(null);

        if (contextMenu != null) {
            clickContextMenu(event.x(), event.y());
            return true;
        }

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

        if (bounds != null && panel(bounds).contains(event.x(), event.y())) {
            if (titleHeight() > 0 && titleBox.isMouseOver(event.x(), event.y())) {
                setFocused(titleBox);
                titleBox.mouseClicked(event, doubleClick);
            } else {
                clickPanel(panel(bounds), event.x(), event.y());
            }

            return true;
        }

        if (bounds != null && editing()) {
            Rect control = editControlAt(bounds, event.x(), event.y());

            if (control != null) {
                clickEditControl(text(), bounds, control);
                return true;
            }
        }

        adding = false;
        Widget clicked = widgetAt(event.x(), event.y());
        wasSelected = clicked != null && clicked == selectedWidget;
        select(clicked);

        if (clicked != null) {
            Rect area = bounds();
            pressed = true;
            pressX = event.x();
            pressY = event.y();
            grabX = event.x() - area.x();
            grabY = event.y() - area.y();
            draggingSlide = editing() ? slideAt(text(), area, event.x(), event.y()) : null;
        }

        return true;
    }

    private void clickEditControl(TextWidget text, Rect bounds, Rect control) {
        if (control.equals(text.addBounds(bounds))) {
            adding = !adding;
            selectedSlide = null;
            expanded = null;
        }

        List<Slide> visible = text.visibleSlides();

        for (int index = 0; index < visible.size(); index++) {
            if (control.equals(text.deleteBounds(bounds, index))) {
                Slide removed = visible.get(index);
                text.remove(removed);

                if (text.visibleSlides().isEmpty()) {
                    removeWidget(text);
                } else if (removed == selectedSlide) {
                    selectedSlide = null;
                    expanded = null;
                }

                return;
            }
        }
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
            text().moveTo(draggingSlide, (int) Math.floor((event.y() - bounds.y() - Widget.PADDING) / text().slideHeight()));
            return true;
        }

        if (pressed && !editing() && (moved || Math.hypot(event.x() - pressX, event.y() - pressY) > DRAG_THRESHOLD)) {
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

        if (pressed && !moved && bounds != null && text() != null) {
            Slide clicked = slideAt(text(), bounds, event.x(), event.y());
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
        if (contextMenu != null) {
            if (event.isEscape()) {
                contextMenu = null;
            }

            return true;
        }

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

        if (bounds != null && (stepX != 0 || stepY != 0)) {
            selectedWidget.x = Hud.clamp(bounds.x() + stepX, width - bounds.width());
            selectedWidget.y = Hud.clamp(bounds.y() + stepY, height - bounds.height());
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
        contextMenu = null;
        releaseColor();
        setFocused(null);
        select(null);
        hud.preview = false;
        layouts.save();
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private Rect bounds() {
        return selectedWidget == null ? null : selectedWidget.bounds(width, height);
    }

    private TextWidget text() {
        return selectedWidget instanceof TextWidget text ? text : null;
    }

    private boolean editing() {
        return text() != null && text().editing;
    }

    private Widget widgetAt(double mouseX, double mouseY) {
        Rect current = bounds();

        if (current != null && current.contains(mouseX, mouseY)) {
            return selectedWidget;
        }

        for (Widget widget : hud.widgets.reversed()) {
            Rect area = widget.bounds(width, height);

            if (area != null && area.contains(mouseX, mouseY)) {
                return widget;
            }
        }

        return null;
    }

    private void select(Widget widget) {
        if (widget == selectedWidget) {
            return;
        }

        if (text() != null) {
            text().editing = false;
        }

        selectedWidget = widget;
        selectedSlide = null;
        expanded = null;
        adding = false;
    }

    private void addWidget(WidgetType type, double mouseX, double mouseY) {
        Widget widget = type.create();
        widget.x = (int) mouseX / GRID * GRID;
        widget.y = (int) mouseY / GRID * GRID;
        hud.widgets.add(widget);
        select(widget);
    }

    private void removeWidget(Widget widget) {
        if (widget == selectedWidget) {
            select(null);
        }

        hud.widgets.remove(widget);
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
        return new Rect(row.right() - TextWidget.DELETE_WIDTH, row.y(), TextWidget.DELETE_WIDTH, row.height());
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
                TextWidget.drawDelete(graphics, delete);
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
        select(null);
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

    private Slide slideAt(TextWidget text, Rect bounds, double mouseX, double mouseY) {
        List<Slide> slides = text.visibleSlides();

        for (int index = 0; index < slides.size(); index++) {
            if (text.slideBounds(bounds, index).contains(mouseX, mouseY)) {
                return slides.get(index);
            }
        }

        return null;
    }

    private Rect editControlAt(Rect bounds, double mouseX, double mouseY) {
        for (int index = 0; index < text().visibleSlides().size(); index++) {
            Rect delete = text().deleteBounds(bounds, index);

            if (delete.contains(mouseX, mouseY)) {
                return delete;
            }
        }

        Rect add = text().addBounds(bounds);
        return add.contains(mouseX, mouseY) ? add : null;
    }

    private List<Control> controls() {
        List<Control> list = new ArrayList<>();

        if (adding) {
            return list;
        }

        if (selectedSlide == null) {
            Widget widget = selectedWidget;
            list.add(new Control.Slider("Transparency", () -> widget.transparency, value -> widget.transparency = (float) value, value -> Math.round(value * 100) + "%"));

            if (widget.sizable()) {
                list.add(new Control.Slider("Size", () -> (widget.scale - Widget.MIN_SCALE) / (widget.maxScale() - Widget.MIN_SCALE), value -> widget.scale = Math.round((Widget.MIN_SCALE + value * (widget.maxScale() - Widget.MIN_SCALE)) * 20) / 20F, value -> Math.round((Widget.MIN_SCALE + value * (widget.maxScale() - Widget.MIN_SCALE)) * 20) * 5 + "%"));
            }

            if (widget instanceof TextWidget text) {
                list.add(new Control.Button(() -> "Align: " + text.align.label, () -> text.align = text.align.next()));
                list.add(new Control.Button(() -> text.editing ? "Stop editing" : "Edit", () -> {
                    text.editing = !text.editing;
                    adding = false;
                }));
            }

            if (widget instanceof GearWidget gear) {
                list.add(new Control.Button(() -> gear.horizontal ? "Horizontal" : "Vertical", () -> gear.horizontal = !gear.horizontal));
            }

            widget.addControls(list);
            widget.colors().forEach(target -> addColor(list, target));

            if (widget.hasBackground()) {
                addColor(list, new Slide.ColorTarget("Background", () -> widget.backgroundColor, value -> widget.backgroundColor = value));
            }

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
        Widget previous = selectedWidget;
        int index = hud.widgets.indexOf(previous);
        SlideType type = text() == null ? null : text().typeOf(selectedSlide);
        boolean wasEditing = editing();

        if (forward) {
            layouts.redo();
        } else {
            layouts.undo();
        }

        if (previous == null || hud.widgets.contains(previous)) {
            return;
        }

        boolean restored = index >= 0 && index < hud.widgets.size() && hud.widgets.get(index).type() == previous.type();
        selectedWidget = restored ? hud.widgets.get(index) : null;
        selectedSlide = null;
        adding = false;

        if (text() != null) {
            text().editing = wasEditing;
            selectedSlide = text().slide(type);
        }

        if (selectedSlide == null) {
            expanded = null;
            setFocused(null);
        }
    }

    private void openContextMenu(double mouseX, double mouseY) {
        Widget target = widgetAt(mouseX, mouseY);

        if (target != null) {
            openMenu(mouseX, mouseY, List.of(new MenuItem("Bring to Front", OUTLINE, () -> reorder(target, true)), new MenuItem("Send to Back", OUTLINE, () -> reorder(target, false)), new MenuItem("Delete Widget", 0xFFFF5555, () -> removeWidget(target))));
            return;
        }

        List<MenuItem> types = Arrays.stream(WidgetType.values()).map(type -> new MenuItem(type.title(), OUTLINE, () -> addWidget(type, mouseX, mouseY))).toList();
        openMenu(mouseX, mouseY, List.of(new MenuItem(ADD_WIDGET, 0xFF55FF55, () -> openMenu(mouseX, mouseY, types))));
    }

    private void reorder(Widget widget, boolean front) {
        hud.widgets.remove(widget);
        hud.widgets.add(front ? hud.widgets.size() : 0, widget);
        select(null);
    }

    private void openMenu(double mouseX, double mouseY, List<MenuItem> items) {
        int menuWidth = items.stream().mapToInt(item -> font.width(item.label())).max().orElse(0) + 16;
        int menuHeight = items.size() * MENU_ROW_HEIGHT + 4;
        contextMenu = new Rect(Hud.clamp((int) mouseX, width - menuWidth), Hud.clamp((int) mouseY, height - menuHeight), menuWidth, menuHeight);
        menuItems = items;
        choosing = false;
        adding = false;
        setFocused(null);
    }

    private void clickContextMenu(double mouseX, double mouseY) {
        Rect menu = contextMenu;
        contextMenu = null;

        for (int index = 0; index < menuItems.size(); index++) {
            if (menuRow(menu, index).contains(mouseX, mouseY)) {
                menuItems.get(index).action().run();
                return;
            }
        }
    }

    private void drawContextMenu(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        contextMenu.fill(graphics, MENU_BACKGROUND);

        for (int index = 0; index < menuItems.size(); index++) {
            Rect row = menuRow(contextMenu, index);

            if (row.contains(mouseX, mouseY)) {
                row.outline(graphics, OUTLINE);
            }

            graphics.centeredText(font, menuItems.get(index).label(), row.x() + row.width() / 2, row.y() + 2, menuItems.get(index).color());
        }
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        Path file = files.stream().filter(Images::supported).findFirst().orElse(null);
        String name = file == null ? null : Images.add(file);

        if (name == null) {
            return;
        }

        if (!(selectedWidget instanceof ImageWidget)) {
            addWidget(WidgetType.IMAGE, width / 2.0, height / 2.0);
        }

        ((ImageWidget) selectedWidget).show(name);
        layouts.save();
    }

    private void openHovered(int mouseX, int mouseY) {
        Rect bounds = bounds();
        Widget widget = bounds != null && panel(bounds).contains(mouseX, mouseY) ? null : widgetAt(mouseX, mouseY);
        Slide hovered = widget instanceof TextWidget text ? slideAt(text, widget.bounds(width, height), mouseX, mouseY) : null;

        Object target = hovered != null ? hovered : widget != null && (widget.hasBackground() || !widget.colors().isEmpty()) ? widget : null;

        if (target != hoveredTarget) {
            hoveredTarget = target;
            hoveredSince = System.nanoTime();
        }

        if (target != null && target != selectedSlide && (target != selectedWidget || selectedSlide != null) && System.nanoTime() - hoveredSince >= HOVER_OPEN_NANOS) {
            select(widget);
            selectedSlide = hovered;
            setFocused(null);
            expanded = null;
        }
    }

    private void dropColor(double mouseX, double mouseY) {
        Rect bounds = bounds();

        if (bounds == null || !panel(bounds).contains(mouseX, mouseY)) {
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
        hoveredTarget = null;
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
        int panelHeight = adding ? Math.max(1, text().availableTypes().size()) * MENU_ROW_HEIGHT + 4 : controlsHeight(controls());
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
        List<SlideType> types = text().availableTypes();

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
            List<SlideType> types = text().availableTypes();

            for (int index = 0; index < types.size(); index++) {
                if (menuRow(panel, index).contains(mouseX, mouseY)) {
                    text().add(types.get(index));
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
        selectedWidget.x = position(newX, bounds.width(), width, guideX);
        selectedWidget.y = position(newY, bounds.height(), height, guideY);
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