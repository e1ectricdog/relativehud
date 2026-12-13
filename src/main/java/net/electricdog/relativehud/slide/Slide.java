package net.electricdog.relativehud.slide;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.network.chat.Component;

public interface Slide {
    Component text();

    SlideStyle style();

    List<Control.Check> options();

    default Component blend(Component text) {
        return style().blend(text);
    }

    default boolean titled() {
        return true;
    }

    default boolean rated() {
        return false;
    }

    default List<ColorTarget> colors() {
        return style().colors();
    }

    record ColorTarget(String name, IntSupplier get, IntConsumer set) {
    }
}