package net.electricdog.relativehud.slide;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

public sealed interface Control {
    record Check(String name, BooleanSupplier enabled, Runnable flip) implements Control {
    }

    record Slider(String name, DoubleSupplier get, DoubleConsumer set, DoubleFunction<String> format) implements Control {
    }

    record Button(Supplier<String> label, Runnable action) implements Control {
    }

    record Header(String name, IntSupplier color, Runnable action) implements Control {
    }

    default int height() {
        return this instanceof Slider ? 26 : 20;
    }
}