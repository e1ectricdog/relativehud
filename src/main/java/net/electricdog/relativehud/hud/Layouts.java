package net.electricdog.relativehud.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Layouts {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Logger LOGGER = LoggerFactory.getLogger("relativehud");

    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("relativehud.json");
    private final Map<String, JsonObject> layouts = new LinkedHashMap<>();
    private final Hud hud;
    private String current;
    private String written = "";

    public Layouts(Hud hud) {
        this.hud = hud;
        read();

        if (layouts.isEmpty()) {
            layouts.put("Layout 1", new Hud().save());
        }

        current = names().getFirst();
        hud.load(layouts.get(current));
        save();
    }

    public List<String> names() {
        return List.copyOf(layouts.keySet());
    }

    public String current() {
        return current;
    }

    public void select(String name) {
        save();
        current = name;
        hud.load(layouts.get(name));
    }

    public void add() {
        int number = 1;

        while (layouts.containsKey("Layout " + number)) {
            number++;
        }

        String name = "Layout " + number;
        layouts.put(name, new Hud().save());
        select(name);
        save();
    }

    public void delete(String name) {
        if (layouts.size() < 2) {
            return;
        }

        layouts.remove(name);

        if (name.equals(current)) {
            current = names().getFirst();
            hud.load(layouts.get(current));
        }

        save();
    }

    public void save() {
        layouts.put(current, hud.save());
        String json = GSON.toJson(layouts);

        if (json.equals(written)) {
            return;
        }

        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, json);
            written = json;
        } catch (IOException exception) {
            LOGGER.error("Could not save layouts", exception);
        }
    }

    private void read() {
        if (!Files.exists(file)) {
            return;
        }

        try {
            JsonParser.parseString(Files.readString(file)).getAsJsonObject().entrySet().forEach(entry -> {
                hud.load(entry.getValue().getAsJsonObject());
                layouts.put(entry.getKey(), hud.save());
            });
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Could not read layouts", exception);
            layouts.clear();
            backup();
        }
    }

    private void backup() {
        try {
            Files.move(file, file.resolveSibling("relativehud.json.bak"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            LOGGER.error("Could not back up layouts", exception);
        }
    }
}