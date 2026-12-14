package net.electricdog.relativehud.hud;

import com.google.gson.JsonObject;
import java.util.List;
import net.electricdog.relativehud.RelativeHudClient;
import net.electricdog.relativehud.slide.Control;
import net.electricdog.relativehud.slide.Slide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class PickupWidget extends Widget {
    private static final int ROW = 18;
    private static final int MAX_ROWS = 6;

    private float duration = 5;
    private int textColor = 0xFFFFFF;

    @Override
    public WidgetType type() {
        return WidgetType.PICKUPS;
    }

    @Override
    protected int width() {
        int text = notices().stream().mapToInt(notice -> Minecraft.getInstance().font.width(label(notice))).max().orElse(-1);
        return text < 0 ? 0 : Math.round((text + 20 + PADDING * 2) * scale);
    }

    @Override
    protected int height() {
        return Math.round((notices().size() * ROW + PADDING * 2) * scale);
    }

    @Override
    public void draw(GuiGraphicsExtractor graphics, Rect bounds) {
        List<Pickups.Notice> notices = notices();
        bounds.fill(graphics, background());
        graphics.pose().pushMatrix();
        graphics.pose().translate(bounds.x(), bounds.y());
        graphics.pose().scale(scale, scale);

        for (int index = 0; index < notices.size(); index++) {
            Pickups.Notice notice = notices.get(index);
            int top = PADDING + index * ROW;
            graphics.item(notice.stack(), PADDING, top + 1);
            graphics.text(Minecraft.getInstance().font, label(notice), PADDING + 20, top + 5, 0xFF000000 | textColor);
        }

        graphics.pose().popMatrix();
    }

    private String label(Pickups.Notice notice) {
        return "+" + notice.amount() + " " + notice.stack().getHoverName().getString();
    }

    private List<Pickups.Notice> notices() {
        List<Pickups.Notice> recent = Pickups.recent(duration);

        if (recent.isEmpty() && RelativeHudClient.HUD.preview) {
            return List.of(new Pickups.Notice(new ItemStack(Items.STONE), 1, 0));
        }

        return recent.subList(Math.max(0, recent.size() - MAX_ROWS), recent.size());
    }

    @Override
    public void addControls(List<Control> list) {
        list.add(new Control.Slider("Duration", () -> (duration - 2) / 8.0, value -> duration = 2 + Math.round(value * 8), value -> (2 + Math.round(value * 8)) + "s"));
    }

    @Override
    public List<Slide.ColorTarget> colors() {
        return List.of(new Slide.ColorTarget("Text", () -> textColor, value -> textColor = value));
    }

    @Override
    public JsonObject save() {
        JsonObject data = super.save();
        data.addProperty("duration", duration);
        data.addProperty("textColor", textColor);
        return data;
    }

    @Override
    public void load(JsonObject data) {
        super.load(data);
        duration = data.get("duration").getAsFloat();
        textColor = data.get("textColor").getAsInt();
    }
}