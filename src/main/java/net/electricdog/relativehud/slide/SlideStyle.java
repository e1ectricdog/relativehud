package net.electricdog.relativehud.slide;

import java.util.List;
import net.electricdog.relativehud.RelativeHudClient;
import net.minecraft.network.chat.Component;

public class SlideStyle {
    public int titleColor = 0xFFFFFF;
    public int valueColor = 0xFFFFFF;
    public boolean performance;
    public boolean extend;

    public Component compose(Entry entry) {
        int tint = performance && entry.rating() >= 0 ? RelativeHudClient.HUD.performanceColors[entry.rating()] : valueColor;
        return Component.empty().append(Component.literal(entry.title()).withColor(titleColor)).append(entry.value().copy().withColor(tint));
    }

    public List<Slide.ColorTarget> colors() {
        return List.of(new Slide.ColorTarget("Title", () -> titleColor, value -> titleColor = value), new Slide.ColorTarget("Value", () -> valueColor, value -> valueColor = value));
    }
}