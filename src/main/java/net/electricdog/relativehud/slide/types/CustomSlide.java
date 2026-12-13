package net.electricdog.relativehud.slide.types;

import java.util.List;
import net.electricdog.relativehud.slide.Control;
import net.electricdog.relativehud.slide.Slide;
import net.electricdog.relativehud.slide.SlideStyle;
import net.minecraft.network.chat.Component;

public class CustomSlide implements Slide {
    private final SlideStyle style = new SlideStyle();

    public CustomSlide() {
        style.originalTitle = "Custom text";
    }

    @Override
    public Component text() {
        return Component.literal(style.title.isEmpty() ? style.originalTitle : style.title).withColor(style.valueColor);
    }

    @Override
    public SlideStyle style() {
        return style;
    }

    @Override
    public List<Control.Check> options() {
        return List.of();
    }

    @Override
    public List<ColorTarget> colors() {
        if (style.gradient) {
            return List.of(new ColorTarget("Start", () -> style.titleColor, value -> style.titleColor = value), new ColorTarget("End", () -> style.valueColor, value -> style.valueColor = value));
        }

        return List.of(new ColorTarget("Text", () -> style.valueColor, value -> style.valueColor = value));
    }
}