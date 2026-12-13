package net.electricdog.relativehud.slide;

import net.minecraft.network.chat.Component;

public record Entry(String title, Component value, int rating) {
    public Entry(String title, Component value) {
        this(title, value, -1);
    }
}