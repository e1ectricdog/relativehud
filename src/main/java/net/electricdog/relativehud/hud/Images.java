package net.electricdog.relativehud.hud;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Images {
    private static final Logger LOGGER = LoggerFactory.getLogger("relativehud");
    private static final int MAX_SIDE = 256;
    private static final int MAX_FRAMES = 200;
    private static final Map<String, Animation> CACHE = new HashMap<>();
    private static int textures;

    public record Frame(Identifier texture, int millis) {
    }

    public record Animation(List<Frame> frames, int width, int height) {
        public Identifier current() {
            long total = frames.stream().mapToLong(Frame::millis).sum();
            long time = System.currentTimeMillis() % Math.max(1, total);

            for (Frame frame : frames) {
                time -= frame.millis();

                if (time < 0) {
                    return frame.texture();
                }
            }

            return frames.getFirst().texture();
        }
    }

    private static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve("relativehud").resolve("images");
    }

    public static boolean supported(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".gif");
    }

    public static List<String> names() {
        try {
            Files.createDirectories(folder());

            try (Stream<Path> files = Files.list(folder())) {
                return files.filter(Images::supported).map(file -> file.getFileName().toString()).sorted().toList();
            }
        } catch (IOException exception) {
            LOGGER.error("Could not list images", exception);
            return List.of();
        }
    }

    public static String add(Path file) {
        String name = file.getFileName().toString();

        try {
            Files.createDirectories(folder());
            Path target = folder().resolve(name);

            if (!Files.exists(target) || !Files.isSameFile(file, target)) {
                Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            LOGGER.error("Could not add image", exception);
            return null;
        }

        Animation old = CACHE.remove(name);

        if (old != null) {
            old.frames().forEach(frame -> Minecraft.getInstance().getTextureManager().release(frame.texture()));
        }

        return name;
    }

    public static Animation get(String name) {
        if (name.isEmpty()) {
            return null;
        }

        Animation animation = CACHE.computeIfAbsent(name, Images::read);
        return animation.frames().isEmpty() ? null : animation;
    }

    private static Animation read(String name) {
        try (ImageInputStream input = ImageIO.createImageInputStream(folder().resolve(name).toFile())) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);

            if (!readers.hasNext()) {
                throw new IOException("Unsupported image");
            }

            ImageReader reader = readers.next();
            reader.setInput(input);

            try {
                return reader.getFormatName().equalsIgnoreCase("gif") ? readGif(reader) : still(reader.read(0));
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Could not read image {}", name, exception);
            return new Animation(List.of(), 0, 0);
        }
    }

    private static Animation still(BufferedImage image) throws IOException {
        BufferedImage scaled = fit(image);
        return new Animation(List.of(new Frame(register(scaled), 100)), scaled.getWidth(), scaled.getHeight());
    }

    private static Animation readGif(ImageReader reader) throws IOException {
        IIOMetadataNode stream = (IIOMetadataNode) reader.getStreamMetadata().getAsTree("javax_imageio_gif_stream_1.0");
        IIOMetadataNode screen = (IIOMetadataNode) stream.getElementsByTagName("LogicalScreenDescriptor").item(0);
        int width = Integer.parseInt(screen.getAttribute("logicalScreenWidth"));
        int height = Integer.parseInt(screen.getAttribute("logicalScreenHeight"));
        BufferedImage canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        List<Frame> frames = new ArrayList<>();
        BufferedImage last = canvas;

        for (int index = 0; index < MAX_FRAMES; index++) {
            BufferedImage raw;

            try {
                raw = reader.read(index);
            } catch (IndexOutOfBoundsException exception) {
                break;
            }

            IIOMetadataNode root = (IIOMetadataNode) reader.getImageMetadata(index).getAsTree("javax_imageio_gif_image_1.0");
            IIOMetadataNode descriptor = (IIOMetadataNode) root.getElementsByTagName("ImageDescriptor").item(0);
            IIOMetadataNode control = (IIOMetadataNode) root.getElementsByTagName("GraphicControlExtension").item(0);
            int left = Integer.parseInt(descriptor.getAttribute("imageLeftPosition"));
            int top = Integer.parseInt(descriptor.getAttribute("imageTopPosition"));
            int delay = control == null ? 10 : Integer.parseInt(control.getAttribute("delayTime"));
            String disposal = control == null ? "none" : control.getAttribute("disposalMethod");
            BufferedImage before = copy(canvas);
            Graphics2D graphics = canvas.createGraphics();
            graphics.drawImage(raw, left, top, null);
            graphics.dispose();
            last = fit(canvas);
            frames.add(new Frame(register(last), (delay <= 1 ? 10 : delay) * 10));

            if (disposal.equals("restoreToPrevious")) {
                canvas = before;
            } else if (disposal.equals("restoreToBackgroundColor")) {
                Graphics2D clear = canvas.createGraphics();
                clear.setBackground(new java.awt.Color(0, 0, 0, 0));
                clear.clearRect(left, top, raw.getWidth(), raw.getHeight());
                clear.dispose();
            }
        }

        return new Animation(frames, last.getWidth(), last.getHeight());
    }

    private static BufferedImage copy(BufferedImage image) {
        BufferedImage copy = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = copy.createGraphics();
        graphics.drawImage(image, 0, 0, null);
        graphics.dispose();
        return copy;
    }

    private static BufferedImage fit(BufferedImage image) {
        double factor = Math.min(1.0, (double) MAX_SIDE / Math.max(image.getWidth(), image.getHeight()));
        int width = Math.max(1, (int) Math.round(image.getWidth() * factor));
        int height = Math.max(1, (int) Math.round(image.getHeight() * factor));
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = result.createGraphics();
        graphics.drawImage(image, 0, 0, width, height, null);
        graphics.dispose();
        return result;
    }

    private static Identifier register(BufferedImage image) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        NativeImage pixels = NativeImage.read(new ByteArrayInputStream(output.toByteArray()));
        Identifier id = Identifier.fromNamespaceAndPath("relativehud", "image/" + textures++);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, pixels));
        return id;
    }
}