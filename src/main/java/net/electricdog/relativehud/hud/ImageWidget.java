package net.electricdog.relativehud.hud;

import com.google.gson.JsonObject;
import java.util.List;
import net.electricdog.relativehud.RelativeHudClient;
import net.electricdog.relativehud.slide.Control;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;

public class ImageWidget extends RotatableWidget {
    private static final int BASE_SIDE = 64;

    private String image = "";

    public ImageWidget() {
        transparency = 0;
    }

    public void show(String name) {
        image = name;
    }

    @Override
    public WidgetType type() {
        return WidgetType.IMAGE;
    }

    @Override
    public float maxScale() {
        return 5.0F;
    }

    @Override
    protected int contentWidth() {
        Images.Animation animation = Images.get(image);

        if (animation == null) {
            return RelativeHudClient.HUD.preview ? Math.round(BASE_SIDE * scale) : 0;
        }

        return Math.max(1, Math.round(animation.width() * fit(animation)));
    }

    @Override
    protected int contentHeight() {
        Images.Animation animation = Images.get(image);
        return animation == null ? Math.round(BASE_SIDE * scale) : Math.max(1, Math.round(animation.height() * fit(animation)));
    }

    private float fit(Images.Animation animation) {
        return BASE_SIDE * scale / Math.max(animation.width(), animation.height());
    }

    @Override
    protected void drawContent(GuiGraphicsExtractor graphics, int width, int height) {
        Images.Animation animation = Images.get(image);

        if (animation == null) {
            new Rect(0, 0, width, height).outline(graphics, 0x80FFFFFF);
            graphics.centeredText(Minecraft.getInstance().font, "Image", width / 2, height / 2 - 4, 0xFFFFFFFF);
            return;
        }

        graphics.pose().scale((float) width / animation.width(), (float) height / animation.height());
        graphics.blit(RenderPipelines.GUI_TEXTURED, animation.current(), 0, 0, 0, 0, animation.width(), animation.height(), animation.width(), animation.height(), alpha() | 0xFFFFFF);
    }

    private String label() {
        if (image.isEmpty()) {
            return "No Image";
        }

        return image.length() > 18 ? image.substring(0, 16) + "..." : image;
    }

    @Override
    public void addControls(List<Control> list) {
        super.addControls(list);
        list.add(new Control.Button(this::label, () -> {
            List<String> names = Images.names();

            if (!names.isEmpty()) {
                image = names.get((names.indexOf(image) + 1) % names.size());
            }
        }));
    }

    @Override
    public JsonObject save() {
        JsonObject data = super.save();
        data.addProperty("image", image);
        return data;
    }

    @Override
    public void load(JsonObject data) {
        super.load(data);
        image = data.get("image").getAsString();
    }
}
