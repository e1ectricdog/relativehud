package net.electricdog.relativehud.hud;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class Hud {
    private static final Gson GSON = new Gson();

    public final List<Widget> widgets = new ArrayList<>();
    // the average performajnce isnt even average i just didnt know what to call it
    public int[] performanceColors = {0xFF5555, 0xFFAA00, 0xFFFF55, 0x55FF55};
    public boolean preview;

    public Hud() {
        widgets.add(new TextWidget());
    }

    public static int clamp(int value, int max) {
        return Math.clamp(value, 0, Math.max(0, max));
    }

    public JsonObject save() {
        JsonObject data = new JsonObject();
        data.add("performanceColors", GSON.toJsonTree(performanceColors));
        JsonArray list = new JsonArray();
        widgets.forEach(widget -> list.add(widget.save()));
        data.add("widgets", list);
        return data;
    }

    public void load(JsonObject data) {
        performanceColors = GSON.fromJson(data.get("performanceColors"), int[].class);
        widgets.clear();

        if (!data.has("widgets")) {
            TextWidget widget = new TextWidget();
            widget.load(data);
            widgets.add(widget);
            return;
        }

        for (JsonElement element : data.getAsJsonArray("widgets")) {
            JsonObject entry = element.getAsJsonObject();
            Widget widget = WidgetType.valueOf(entry.get("type").getAsString()).create();
            widget.load(entry);
            widgets.add(widget);
        }
    }

    public void draw(GuiGraphicsExtractor graphics) {
        for (Widget widget : widgets) {
            Rect bounds = widget.bounds(graphics.guiWidth(), graphics.guiHeight());

            if (bounds != null) {
                widget.draw(graphics, bounds);
            }
        }
    }
}
