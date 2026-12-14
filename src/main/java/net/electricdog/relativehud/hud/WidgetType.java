package net.electricdog.relativehud.hud;

import java.util.function.Supplier;

public enum WidgetType {
    TEXT("Text", TextWidget::new),
    GEAR("Gear", GearWidget::new),
    KEYSTROKES("Keystrokes", KeystrokesWidget::new),
    PICKUPS("Pickup Notifier", PickupWidget::new),
    COMPASS("Compass", CompassWidget::new),
    IMAGE("Image", ImageWidget::new),
    SHAPE("Shape", ShapeWidget::new);

    private final String title;
    private final Supplier<Widget> factory;

    WidgetType(String title, Supplier<Widget> factory) {
        this.title = title;
        this.factory = factory;
    }

    public String title() {
        return title;
    }

    public Widget create() {
        return factory.get();
    }
}