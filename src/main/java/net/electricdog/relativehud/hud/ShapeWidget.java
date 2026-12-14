package net.electricdog.relativehud.hud;

import com.google.gson.JsonObject;
import java.util.List;
import net.electricdog.relativehud.slide.Control;
import net.electricdog.relativehud.slide.Slide;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class ShapeWidget extends RotatableWidget {
    private static final int MIN_SIDE = 4;
    private static final int MAX_SIDE = 240;

    public enum Shape {
        RECTANGLE("Rectangle"),
        ROUNDED("Rounded"),
        CIRCLE("Circle"),
        TRIANGLE("Triangle");

        private final String label;

        Shape(String label) {
            this.label = label;
        }
    }

    private Shape shape = Shape.RECTANGLE;
    private int shapeWidth = 60;
    private int shapeHeight = 40;
    private int color = 0x000000;

    @Override
    public WidgetType type() {
        return WidgetType.SHAPE;
    }

    @Override
    public boolean sizable() {
        return false;
    }

    @Override
    protected int contentWidth() {
        return shapeWidth;
    }

    @Override
    protected int contentHeight() {
        return shapeHeight;
    }

    @Override
    protected void drawContent(GuiGraphicsExtractor graphics, int width, int height) {
        int fill = alpha() | color;

        for (int row = 0; row < height; row++) {
            int inset = inset(row, width, height);

            if (width > inset * 2) {
                graphics.fill(inset, row, width - inset, row + 1, fill);
            }
        }
    }

    private int inset(int row, int width, int height) {
        return switch (shape) {
            case RECTANGLE -> 0;
            case ROUNDED -> {
                int radius = Math.min(6, Math.min(width, height) / 2);
                double distance = row < radius ? radius - row - 0.5 : row >= height - radius ? row - (height - radius) + 0.5 : 0;
                yield (int) Math.round(radius - Math.sqrt(radius * radius - distance * distance));
            }
            case CIRCLE -> {
                double distance = (row + 0.5) / height * 2 - 1;
                yield (int) Math.round(width / 2.0 * (1 - Math.sqrt(1 - distance * distance)));
            }
            case TRIANGLE -> (int) Math.round(width / 2.0 * (1 - (row + 1.0) / height));
        };
    }

    private static int side(double value) {
        return MIN_SIDE + (int) Math.round(value * (MAX_SIDE - MIN_SIDE));
    }

    @Override
    public void addControls(List<Control> list) {
        super.addControls(list);
        list.add(new Control.Button(() -> shape.label, () -> shape = Shape.values()[(shape.ordinal() + 1) % Shape.values().length]));
        list.add(new Control.Slider("Width", () -> (shapeWidth - MIN_SIDE) / (double) (MAX_SIDE - MIN_SIDE), value -> shapeWidth = side(value), value -> String.valueOf(side(value))));
        list.add(new Control.Slider("Height", () -> (shapeHeight - MIN_SIDE) / (double) (MAX_SIDE - MIN_SIDE), value -> shapeHeight = side(value), value -> String.valueOf(side(value))));
    }

    @Override
    public List<Slide.ColorTarget> colors() {
        return List.of(new Slide.ColorTarget("Color", () -> color, value -> color = value));
    }

    @Override
    public JsonObject save() {
        JsonObject data = super.save();
        data.addProperty("shape", shape.name());
        data.addProperty("width", shapeWidth);
        data.addProperty("height", shapeHeight);
        data.addProperty("color", color);
        return data;
    }

    @Override
    public void load(JsonObject data) {
        super.load(data);
        shape = Shape.valueOf(data.get("shape").getAsString());
        shapeWidth = data.get("width").getAsInt();
        shapeHeight = data.get("height").getAsInt();
        color = data.get("color").getAsInt();
    }
}
