package net.electricdog.relativehud.slide;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.electricdog.relativehud.RelativeHudClient;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

public class SlideStyle {
    public int titleColor = 0xFFFFFF;
    public int valueColor = 0xFFFFFF;
    public boolean performance;
    public boolean extend;
    public boolean gradient;
    public String title = "";
    public String originalTitle = "";

    public Component compose(Entry entry) {
        int tint = performance && entry.rating() >= 0 ? RelativeHudClient.HUD.performanceColors[entry.rating()] : valueColor;
        originalTitle = entry.title();
        String shown = title.isEmpty() ? originalTitle : title.equals(" ") ? "" : title;
        return Component.empty().append(Component.literal(shown).withColor(titleColor)).append(entry.value().copy().withColor(tint));
    }

    public Component blend(Component text) {
        List<Run> runs = new ArrayList<>();
        text.visit((style, part) -> {
            runs.add(new Run(style, part));
            return Optional.empty();
        }, Style.EMPTY);

        int length = runs.stream().mapToInt(run -> run.text().codePointCount(0, run.text().length())).sum();
        MutableComponent result = Component.empty();
        int position = 0;

        for (int index = 0; index < runs.size(); index++) {
            Run run = runs.get(index);
            int end = endColor(runs, index);

            for (int codePoint : run.text().codePoints().toArray()) {
                int color = mix(titleColor, end, position++ / (float) Math.max(1, length - 1));
                result.append(Component.literal(Character.toString(codePoint)).setStyle(run.style().withColor(color)));
            }
        }

        return result;
    }

    public static Component spread(Component text, int... stops) {
        int[] codePoints = text.getString().codePoints().toArray();
        MutableComponent result = Component.empty();

        for (int index = 0; index < codePoints.length; index++) {
            float position = index / (float) Math.max(1, codePoints.length - 1) * (stops.length - 1);
            int stop = Math.min((int) position, stops.length - 2);
            result.append(Component.literal(Character.toString(codePoints[index])).withColor(mix(stops[stop], stops[stop + 1], position - stop)));
        }

        return result;
    }

    private int endColor(List<Run> runs, int index) {
        for (int next = index; next < runs.size(); next++) {
            if (runs.get(next).color() != titleColor) {
                return runs.get(next).color();
            }
        }

        for (int previous = index - 1; previous >= 0; previous--) {
            if (runs.get(previous).color() != titleColor) {
                return runs.get(previous).color();
            }
        }

        return titleColor;
    }

    private static int mix(int from, int to, float amount) {
        int color = 0;

        for (int shift = 0; shift <= 16; shift += 8) {
            int start = (from >> shift) & 255;
            int end = (to >> shift) & 255;
            color |= Math.round(start + (end - start) * amount) << shift;
        }

        return color;
    }

    private record Run(Style style, String text) {
        int color() {
            return style.getColor() == null ? 0xFFFFFF : style.getColor().getValue();
        }
    }

    public List<Slide.ColorTarget> colors() {
        return List.of(new Slide.ColorTarget("Title", () -> titleColor, value -> titleColor = value), new Slide.ColorTarget("Value", () -> valueColor, value -> valueColor = value));
    }
}