package net.electricdog.relativehud.slide.types;

import java.util.List;
import net.electricdog.relativehud.slide.Control;
import net.electricdog.relativehud.slide.Slide;
import net.electricdog.relativehud.slide.SlideStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;

public class ServerSlide implements Slide {
    private final SlideStyle style = new SlideStyle();

    @Override
    public Component text() {
        ServerData server = Minecraft.getInstance().getCurrentServer();
        return Component.literal(server == null ? "Singleplayer" : server.ip).withColor(style.valueColor);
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
    public boolean titled() {
        return false;
    }

    @Override
    public List<ColorTarget> colors() {
        if (style.gradient) {
            return List.of(new ColorTarget("Start", () -> style.titleColor, value -> style.titleColor = value), new ColorTarget("End", () -> style.valueColor, value -> style.valueColor = value));
        }

        return List.of(new ColorTarget("Address", () -> style.valueColor, value -> style.valueColor = value));
    }
}