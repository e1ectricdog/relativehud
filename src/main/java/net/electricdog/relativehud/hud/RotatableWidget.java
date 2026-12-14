package net.electricdog.relativehud.hud;

import com.google.gson.JsonObject;
import java.util.List;
import net.electricdog.relativehud.slide.Control;
import net.minecraft.client.gui.GuiGraphicsExtractor;

//thanks jane

public abstract class RotatableWidget extends Widget {
    private int rotation;

    protected abstract int contentWidth();

    protected abstract int contentHeight();

    protected abstract void drawContent(GuiGraphicsExtractor graphics, int width, int height);

    @Override
    public boolean hasBackground() {
        return false;
    }

    @Override
    protected int width() {
        return contentWidth() <= 0 ? 0 : extent(contentWidth(), contentHeight());
    }

    @Override
    protected int height() {
        return extent(contentHeight(), contentWidth());
    }

    private int extent(int along, int across) {
        double radians = Math.toRadians(rotation);
        return Math.max(1, (int) Math.ceil(Math.abs(along * Math.cos(radians)) + Math.abs(across * Math.sin(radians)) - 0.001));
    }

    @Override
    public void draw(GuiGraphicsExtractor graphics, Rect bounds) {
        int width = contentWidth();
        int height = contentHeight();
        graphics.pose().pushMatrix();
        graphics.pose().translate(bounds.x() + bounds.width() / 2F, bounds.y() + bounds.height() / 2F);
        graphics.pose().rotate((float) Math.toRadians(rotation));
        graphics.pose().translate(-width / 2F, -height / 2F);
        drawContent(graphics, width, height);
        graphics.pose().popMatrix();
    }

    @Override
    public void addControls(List<Control> list) {
        list.add(new Control.Button(() -> "Rotation: " + rotation + "\u00b0", () -> rotation = (rotation + 45) % 360));
    }

    @Override
    public JsonObject save() {
        JsonObject data = super.save();
        data.addProperty("rotation", rotation);
        return data;
    }

    @Override
    public void load(JsonObject data) {
        super.load(data);
        rotation = data.get("rotation").getAsInt();
    }
}