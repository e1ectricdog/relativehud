package net.electricdog.relativehud.slide.types;

import java.util.List;
import net.electricdog.relativehud.slide.Control;
import net.electricdog.relativehud.slide.Slide;
import net.electricdog.relativehud.slide.SlideStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class CoordinatesSlide implements Slide {
    private final SlideStyle style = new SlideStyle();
    private final int[] axisColors = {0xFF5555, 0x55FF55, 0x5555FF};
    private boolean colorful;

    @Override
    public Component text() {
        Minecraft client = Minecraft.getInstance();

        if (client.player == null || client.showOnlyReducedInfo()) {
            return null;
        }

        return Component.empty().append(part("X: " + client.player.getBlockX() + "  ", 0)).append(part("Y: " + client.player.getBlockY() + "  ", 1)).append(part("Z: " + client.player.getBlockZ(), 2));
    }

    @Override
    public Component blend(Component text) {
        return colorful ? SlideStyle.spread(text, axisColors) : style.blend(text);
    }

    @Override
    public SlideStyle style() {
        return style;
    }

    @Override
    public List<Control.Check> options() {
        return List.of(new Control.Check("Colorful", () -> colorful, () -> colorful = !colorful));
    }

    @Override
    public List<ColorTarget> colors() {
        if (!colorful) {
            if (style.gradient) {
                return List.of(new ColorTarget("Start", () -> style.titleColor, value -> style.titleColor = value), new ColorTarget("End", () -> style.valueColor, value -> style.valueColor = value));
            }

            return List.of(new ColorTarget("Text", () -> style.valueColor, value -> style.valueColor = value));
        }

        return List.of(new ColorTarget("X", () -> axisColors[0], value -> axisColors[0] = value), new ColorTarget("Y", () -> axisColors[1], value -> axisColors[1] = value), new ColorTarget("Z", () -> axisColors[2], value -> axisColors[2] = value));
    }

    private Component part(String text, int axis) {
        return Component.literal(text).withColor(colorful ? axisColors[axis] : style.valueColor);
    }
}