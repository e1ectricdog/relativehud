package net.electricdog.relativehud.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.electricdog.relativehud.slide.Slide;
import net.electricdog.relativehud.slide.SlideType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public class TextWidget extends Widget {
    public static final int SLIDE_HEIGHT = 14;
    public static final int DELETE_WIDTH = 14;
    public static final int MIN_INNER_WIDTH = 40;
    public static final String ADD_SLIDE = "+ Add Slide";

    public enum Align {
        LEFT("Left"),
        CENTER("Center"),
        RIGHT("Right");

        public final String label;

        Align(String label) {
            this.label = label;
        }

        public Align next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private final Map<SlideType, Slide> slides = new LinkedHashMap<>();

    public Align align = Align.CENTER;
    public boolean editing;

    public TextWidget() {
        add(SlideType.COORDINATES);
    }

    public void add(SlideType type) {
        slides.putIfAbsent(type, type.create());
    }

    public void moveTo(Slide slide, int visibleIndex) {
        List<Slide> visible = visibleSlides();
        int from = visible.indexOf(slide);

        if (from < 0 || visible.isEmpty()) {
            return;
        }

        Slide target = visible.get(Math.clamp(visibleIndex, 0, visible.size() - 1));

        if (target == slide) {
            return;
        }

        // complicated much?
        List<Map.Entry<SlideType, Slide>> entries = new ArrayList<>();
        slides.forEach((type, existing) -> entries.add(Map.entry(type, existing)));
        Map.Entry<SlideType, Slide> moving = entries.stream().filter(entry -> entry.getValue() == slide).findFirst().orElseThrow();
        entries.remove(moving);
        int at = entries.indexOf(entries.stream().filter(entry -> entry.getValue() == target).findFirst().orElseThrow());
        entries.add(from < visible.indexOf(target) ? at + 1 : at, moving);
        slides.clear();
        entries.forEach(entry -> slides.put(entry.getKey(), entry.getValue()));
    }

    public SlideType typeOf(Slide slide) {
        return slides.entrySet().stream().filter(entry -> entry.getValue() == slide).map(Map.Entry::getKey).findFirst().orElse(null);
    }

    public Slide slide(SlideType type) {
        return slides.get(type);
    }

    public void remove(Slide slide) {
        slides.values().removeIf(existing -> existing == slide);
    }

    public List<SlideType> availableTypes() {
        return Arrays.stream(SlideType.values()).filter(type -> !slides.containsKey(type)).toList();
    }

    @Override
    public WidgetType type() {
        return WidgetType.TEXT;
    }

    @Override
    public JsonObject save() {
        JsonObject data = super.save();
        data.addProperty("align", align.name());
        JsonArray list = new JsonArray();

        slides.forEach((type, slide) -> {
            JsonObject entry = new JsonObject();
            entry.addProperty("type", type.name());
            entry.addProperty("title", slide.style().title);
            entry.addProperty("titleColor", slide.style().titleColor);
            entry.addProperty("valueColor", slide.style().valueColor);
            entry.addProperty("performance", slide.style().performance);
            entry.addProperty("extend", slide.style().extend);
            entry.addProperty("gradient", slide.style().gradient);
            JsonObject options = new JsonObject();
            slide.options().forEach(option -> options.addProperty(option.name(), option.enabled().getAsBoolean()));
            entry.add("options", options);
            JsonObject colors = new JsonObject();
            slide.colors().forEach(color -> colors.addProperty(color.name(), color.get().getAsInt()));
            entry.add("colors", colors);
            list.add(entry);
        });

        data.add("slides", list);
        return data;
    }

    @Override
    public void load(JsonObject data) {
        super.load(data);
        align = Align.valueOf(data.get("align").getAsString());
        slides.clear();

        for (JsonElement element : data.getAsJsonArray("slides")) {
            JsonObject entry = element.getAsJsonObject();
            SlideType type = SlideType.valueOf(entry.get("type").getAsString());
            Slide slide = type.create();
            slide.style().title = entry.has("title") ? entry.get("title").getAsString() : "";
            slide.style().titleColor = entry.get("titleColor").getAsInt();
            slide.style().valueColor = entry.get("valueColor").getAsInt();
            slide.style().performance = entry.get("performance").getAsBoolean();
            slide.style().extend = entry.get("extend").getAsBoolean();
            slide.style().gradient = entry.has("gradient") && entry.get("gradient").getAsBoolean();
            JsonObject options = entry.getAsJsonObject("options");

            slide.options().forEach(option -> {
                if (options.has(option.name()) && options.get(option.name()).getAsBoolean() != option.enabled().getAsBoolean()) {
                    option.flip().run();
                }
            });

            JsonObject colors = entry.getAsJsonObject("colors");

            slide.colors().forEach(color -> {
                if (colors.has(color.name())) {
                    color.set().accept(colors.get(color.name()).getAsInt());
                }
            });

            slides.put(type, slide);
        }
    }

    public List<Slide> visibleSlides() {
        return slides.values().stream().filter(slide -> slide.text() != null).toList();
    }

    public int slideHeight() {
        return Math.round(SLIDE_HEIGHT * scale);
    }

    private int textWidth(Component text) {
        return Math.round(Minecraft.getInstance().font.width(text) * scale);
    }

    private boolean extending(Slide slide) {
        return !editing && slide.style().extend;
    }

    @Override
    protected int width() {
        List<Slide> visible = visibleSlides();

        if (visible.isEmpty() && !editing) {
            return 0;
        }

        int inner = visible.stream().filter(slide -> !extending(slide)).mapToInt(slide -> textWidth(slide.text())).max().orElse(MIN_INNER_WIDTH);
        int width = inner + 8 + PADDING * 2;

        if (editing) {
            width = Math.max(width + DELETE_WIDTH, Minecraft.getInstance().font.width(ADD_SLIDE) + 8 + PADDING * 2);
        }

        return width;
    }

    @Override
    protected int height() {
        return (visibleSlides().size() + (editing ? 1 : 0)) * slideHeight() + PADDING * 2;
    }

    public Rect slideBounds(Rect bounds, int index) {
        return new Rect(bounds.x() + PADDING, bounds.y() + PADDING + index * slideHeight(), bounds.width() - PADDING * 2 - (editing ? DELETE_WIDTH : 0), slideHeight());
    }

    public Rect deleteBounds(Rect bounds, int index) {
        Rect slide = slideBounds(bounds, index);
        return new Rect(slide.right(), slide.y(), DELETE_WIDTH, slideHeight());
    }

    public Rect addBounds(Rect bounds) {
        return new Rect(bounds.x() + PADDING, bounds.y() + PADDING + visibleSlides().size() * slideHeight(), bounds.width() - PADDING * 2, slideHeight());
    }

    private Rect textArea(Rect bounds, int index, Slide slide, int screenWidth) {
        Rect base = slideBounds(bounds, index);

        if (!extending(slide)) {
            return base;
        }

        int overflow = textWidth(slide.text()) + 8 - base.width();

        if (overflow <= 0) {
            return base;
        }

        double weight = switch (align) {
            case LEFT -> 0.0;
            case CENTER -> Math.clamp((bounds.x() + bounds.width() / 2.0) / Math.max(1, screenWidth), 0.0, 1.0);
            case RIGHT -> 1.0;
        };

        int growLeft = (int) Math.round(overflow * weight);
        return new Rect(base.x() - growLeft, base.y(), base.width() + overflow, base.height());
    }

    private void drawText(GuiGraphicsExtractor graphics, Slide slide, Rect area) {
        Minecraft client = Minecraft.getInstance();
        Component text = slide.text();
        int width = textWidth(text);

        float left = switch (align) {
            case LEFT -> area.x() + 4;
            case RIGHT -> area.right() - 4 - width;
            default -> area.x() + (area.width() - width) / 2F;
        };

        float top = area.y() + (slideHeight() - client.font.lineHeight * scale) / 2F + scale;
        graphics.pose().pushMatrix();
        graphics.pose().translate(left, top);
        graphics.pose().scale(scale, scale);
        graphics.text(client.font, slide.style().gradient ? slide.blend(text) : text, 0, 0, 0xFFFFFFFF);
        graphics.pose().popMatrix();
    }

    public static void drawDelete(GuiGraphicsExtractor graphics, Rect button) {
        int left = button.x() + 3;
        int top = button.y() + (button.height() - 10) / 2;
        graphics.fill(left + 2, top, left + 5, top + 1, 0xFFFF5555);
        graphics.fill(left, top + 1, left + 7, top + 3, 0xFFFF5555);
        graphics.fill(left + 1, top + 4, left + 6, top + 10, 0xFFFF5555);
    }

    @Override
    public void draw(GuiGraphicsExtractor graphics, Rect bounds) {
        Minecraft client = Minecraft.getInstance();
        List<Slide> visible = visibleSlides();
        int background = background();

        bounds.fill(graphics, background);

        for (int index = 0; index < visible.size(); index++) {
            Slide slide = visible.get(index);
            Rect area = textArea(bounds, index, slide, graphics.guiWidth());

            if (area.x() < bounds.x()) {
                graphics.fill(area.x(), area.y(), bounds.x(), area.bottom(), background);
            }

            if (area.right() > bounds.right()) {
                graphics.fill(bounds.right(), area.y(), area.right(), area.bottom(), background);
            }

            drawText(graphics, slide, area);

            if (editing) {
                drawDelete(graphics, deleteBounds(bounds, index));
            }
        }

        if (editing) {
            Rect add = addBounds(bounds);
            graphics.centeredText(client.font, ADD_SLIDE, add.x() + add.width() / 2, add.y() + (add.height() - client.font.lineHeight) / 2 + 1, 0xFF55FF55);
        }
    }
}