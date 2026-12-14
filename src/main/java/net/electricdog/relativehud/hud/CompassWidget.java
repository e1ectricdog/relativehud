package net.electricdog.relativehud.hud;

import com.google.gson.JsonObject;
import java.util.List;
import net.electricdog.relativehud.slide.Slide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class CompassWidget extends Widget {
    private static final int WIDTH = 120;
    private static final int HEIGHT = 18;
    private static final String[] POINTS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    private int textColor = 0xFFFFFF;
    private int northColor = 0xFF5555;

    @Override
    public WidgetType type() {
        return WidgetType.COMPASS;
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

        if (client.showOnlyReducedInfo()) {
            return;
        }

        float heading = client.player == null ? 0 : client.player.getYRot() + 180;
        bounds.fill(graphics, background());
        graphics.pose().pushMatrix();
        graphics.pose().translate(bounds.x(), bounds.y());
        graphics.pose().scale(scale, scale);

        for (int degrees = 0; degrees < 360; degrees += 15) {
            float offset = (((degrees - heading) % 360) + 540) % 360 - 180;

            if (Math.abs(offset) > 80) {
                continue;
            }

            int x = Math.round(WIDTH / 2F + offset * 2 / 3);

            if (degrees % 45 == 0) {
                graphics.centeredText(client.font, POINTS[degrees / 45], x, 3, 0xFF000000 | (degrees == 0 ? northColor : textColor));
            } else {
                graphics.fill(x, 5, x + 1, 9, 0xFF000000 | textColor);
            }
        }

        graphics.fill(WIDTH / 2, 13, WIDTH / 2 + 1, HEIGHT, 0xFF000000 | textColor);
        graphics.pose().popMatrix();
    }

    @Override
    public List<Slide.ColorTarget> colors() {
        return List.of(new Slide.ColorTarget("Text", () -> textColor, value -> textColor = value), new Slide.ColorTarget("North", () -> northColor, value -> northColor = value));
    }

    @Override
    public JsonObject save() {
        JsonObject data = super.save();
        data.addProperty("textColor", textColor);
        data.addProperty("northColor", northColor);
        return data;
    }

    @Override
    public void load(JsonObject data) {
        super.load(data);
        textColor = data.get("textColor").getAsInt();
        northColor = data.get("northColor").getAsInt();
    }
}