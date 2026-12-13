package net.electricdog.relativehud.slide.types;

import java.util.List;
import java.util.function.Supplier;
import net.electricdog.relativehud.slide.Control;
import net.electricdog.relativehud.slide.Entry;
import net.electricdog.relativehud.slide.Slide;
import net.electricdog.relativehud.slide.SlideStyle;
import net.minecraft.network.chat.Component;

public class InfoSlide implements Slide {
    private final Supplier<Entry> source;
    private final boolean rated;
    private final SlideStyle style = new SlideStyle();

    public InfoSlide(Supplier<Entry> source) {
        this(source, false);
    }

    public InfoSlide(Supplier<Entry> source, boolean rated) {
        this.source = source; // do you think sauce owns this word because they got their way
        this.rated = rated; // if rats owned this word do you think they would pronounce it ratted rather than rayted
    }

    @Override
    public Component text() {
        Entry entry = source.get();
        return entry == null ? null : style.compose(entry);
    }

    @Override
    public SlideStyle style() {
        return style;
    }

    @Override
    public boolean rated() {
        return rated;
    }

    @Override
    public List<Control.Check> options() {
        return rated ? List.of(new Control.Check("Color by performance", () -> style.performance, () -> style.performance = !style.performance)) : List.of();
    }
}
