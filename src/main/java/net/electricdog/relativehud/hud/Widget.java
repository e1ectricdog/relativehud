package net.electricdog.relativehud.hud;

import com.google.gson.JsonObject;
import java.util.List;
import net.electricdog.relativehud.slide.Control;
import net.electricdog.relativehud.slide.Slide;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public abstract class Widget {
    public static final int PADDING = 3;
    public static final float MIN_SCALE = 0.5F;
    public static final float MAX_SCALE = 2.0F;

    public int x = 5;
    public int y = 5;
    public float transparency = 0.44F;
    public float scale = 1.0F;
    public int backgroundColor;

    public abstract WidgetType type();

    public abstract void draw(GuiGraphicsExtractor graphics, Rect bounds);

    protected abstract int width();

    protected abstract int height();

    public boolean hasBackground() {
        return true;
    }

    public boolean sizable() {
        return true;
    }

    public float maxScale() {
        return MAX_SCALE;
    }

    public void addControls(List<Control> list) {
    }

    public List<Slide.ColorTarget> colors() {
        return List.of();
    }

    public Rect bounds(int screenWidth, int screenHeight) {
        int width = width();

        if (width <= 0) {
            return null;
        }

        int height = height();
        return new Rect(Hud.clamp(x, screenWidth - width), Hud.clamp(y, screenHeight - height), width, height);
    }

    protected int alpha() {
        return Math.round((1 - transparency) * 255) << 24;
    }

    protected int background() {
        return alpha() | backgroundColor;
    }

    public JsonObject save() {
        JsonObject data = new JsonObject();
        data.addProperty("type", type().name());
        data.addProperty("x", x);
        data.addProperty("y", y);
        data.addProperty("transparency", transparency);
        data.addProperty("scale", scale);
        data.addProperty("backgroundColor", backgroundColor);
        return data;
    }

    public void load(JsonObject data) {
        x = data.get("x").getAsInt();
        y = data.get("y").getAsInt();
        transparency = data.get("transparency").getAsFloat();
        scale = data.get("scale").getAsFloat();
        backgroundColor = data.has("backgroundColor") ? data.get("backgroundColor").getAsInt() : 0;
    }
}