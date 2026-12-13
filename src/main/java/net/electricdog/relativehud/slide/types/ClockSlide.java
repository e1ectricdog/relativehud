package net.electricdog.relativehud.slide.types;

import java.util.List;
import java.util.function.Function;
import net.electricdog.relativehud.slide.Control;
import net.electricdog.relativehud.slide.Entry;
import net.electricdog.relativehud.slide.Slide;
import net.electricdog.relativehud.slide.SlideStyle;
import net.minecraft.network.chat.Component;

public class ClockSlide implements Slide {
    private final Function<Boolean, Entry> source;
    private final SlideStyle style = new SlideStyle();
    private boolean twelveHour;

    public ClockSlide(Function<Boolean, Entry> source) {
        this.source = source;
    }

    @Override
    public Component text() {
        Entry entry = source.apply(twelveHour);
        return entry == null ? null : style.compose(entry);
    }

    @Override
    public SlideStyle style() {
        return style;
    }

    @Override
    public List<Control.Check> options() {
        return List.of(new Control.Check("12 hour", () -> twelveHour, () -> twelveHour = !twelveHour));
    }
}
