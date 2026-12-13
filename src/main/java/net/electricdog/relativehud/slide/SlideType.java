package net.electricdog.relativehud.slide;

import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.function.Supplier;
import net.electricdog.relativehud.slide.types.ClockSlide;
import net.electricdog.relativehud.slide.types.CoordinatesSlide;
import net.electricdog.relativehud.slide.types.CustomSlide;
import net.electricdog.relativehud.slide.types.InfoSlide;
import net.electricdog.relativehud.slide.types.ServerSlide;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public enum SlideType {
    COORDINATES("Coordinates", CoordinatesSlide::new),
    BIOME("Biome", () -> new InfoSlide(SlideType::biome)),
    TIME("Time", () -> new ClockSlide(SlideType::time)),
    REAL_TIME("Real time", () -> new ClockSlide(SlideType::realTime)),
    FACING("Facing", () -> new InfoSlide(SlideType::facing)),
    DAY("Day count", () -> new InfoSlide(SlideType::day)),
    FPS("FPS", () -> new InfoSlide(SlideType::fps, true)),
    VERSION("Game version", () -> new InfoSlide(SlideType::version)),
    DIFFICULTY("Difficulty", () -> new InfoSlide(SlideType::difficulty)),
    SPEED("Player speed", () -> new InfoSlide(SlideType::speed)),
    TPS("TPS", () -> new InfoSlide(SlideType::tps, true)),
    TARGET("Looking at", () -> new InfoSlide(SlideType::target)),
    // need mixin to show entities in render versus existing where the camera is looking? ya but cant be bothered
    ENTITIES("Entities", () -> new InfoSlide(SlideType::entities)),
    CPS("CPS", () -> new InfoSlide(SlideType::cps)),
    PLAY_TIME("Play time", () -> new InfoSlide(SlideType::playTime)),
    SERVER("Server address", ServerSlide::new),
    CUSTOM("Custom text", CustomSlide::new);

    private static long tpsSampleNanos;
    private static long tpsSampleTicks;
    private static double tpsEstimate = -1;
    private static long fpsSampleNanos;
    private static long fpsTotal;
    private static long fpsSamples;
    private static final ArrayDeque<Long> leftClicks = new ArrayDeque<>();
    private static final ArrayDeque<Long> rightClicks = new ArrayDeque<>();
    private static boolean leftDown;
    private static boolean rightDown;
    private static long joinedNanos = System.nanoTime();

    private final String title;
    private final Supplier<Slide> factory;

    SlideType(String title, Supplier<Slide> factory) {
        this.title = title;
        this.factory = factory;
    }

    public String title() {
        return title;
    }

    public Slide create() {
        return factory.get();
    }

    public static void sampleClicks() {
        MouseHandler mouse = Minecraft.getInstance().mouseHandler;
        long now = System.nanoTime();
        boolean left = mouse.isLeftPressed();
        boolean right = mouse.isRightPressed();

        if (left && !leftDown) {
            leftClicks.add(now);
        }

        if (right && !rightDown) {
            rightClicks.add(now);
        }

        leftDown = left;
        rightDown = right;
    }

    public static void resetPlayTime() {
        joinedNanos = System.nanoTime();
    }

    private static int recent(ArrayDeque<Long> clicks) {
        long cutoff = System.nanoTime() - 1_000_000_000L;

        while (!clicks.isEmpty() && clicks.peekFirst() < cutoff) {
            clicks.removeFirst();
        }

        return clicks.size();
    }

    private static Entry cps() {
        return entry("CPS: ", recent(leftClicks) + " | " + recent(rightClicks));
    }

    private static Entry playTime() {
        long seconds = (System.nanoTime() - joinedNanos) / 1_000_000_000L;
        return entry("Play time: ", String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60));
    }

    private static Entry entry(String title, String value) {
        return new Entry(title, Component.literal(value));
    }

    private static boolean unavailable(Minecraft client) {
        return client.player == null || client.level == null;
    }

    private static Entry biome() {
        Minecraft client = Minecraft.getInstance();

        if (unavailable(client) || client.showOnlyReducedInfo()) {
            return null;
        }

        return client.level.getBiome(client.player.blockPosition()).unwrapKey().map(key -> new Entry("Biome: ", Component.translatable("biome." + key.identifier().getNamespace() + "." + key.identifier().getPath()))).orElse(null);
    }

    private static String clock(int hours, int minutes, boolean twelveHour) {
        if (!twelveHour) {
            return String.format(Locale.ROOT, "%02d:%02d", hours, minutes);
        }

        int shown = hours % 12 == 0 ? 12 : hours % 12;
        return String.format(Locale.ROOT, "%d:%02d %s", shown, minutes, hours < 12 ? "AM" : "PM");
    }

    private static Entry time(boolean twelveHour) {
        Minecraft client = Minecraft.getInstance();

        if (unavailable(client)) {
            return null;
        }

        long ticks = Math.floorMod(client.level.getDefaultClockTime() + 6000L, 24000L);
        return entry("Time: ", clock((int) (ticks / 1000), (int) (ticks % 1000 * 60 / 1000), twelveHour));
    }

    private static Entry realTime(boolean twelveHour) {
        LocalTime now = LocalTime.now();
        return entry("Real time: ", clock(now.getHour(), now.getMinute(), twelveHour));
    }

    private static Entry facing() {
        Minecraft client = Minecraft.getInstance();

        if (unavailable(client)) {
            return null;
        }

        Direction direction = client.player.getDirection();
        String name = direction.getName();
        String axis = (direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? "+" : "-") + direction.getAxis().getName().toUpperCase(Locale.ROOT);
        return entry("Facing: ", name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1) + " (" + axis + ")");
    }

    private static Entry day() {
        Minecraft client = Minecraft.getInstance();
        return unavailable(client) ? null : entry("Day: ", String.valueOf(client.level.getDefaultClockTime() / 24000L));
    }

    private static Entry fps() {
        int fps = Minecraft.getInstance().getFps();
        long now = System.nanoTime();

        if (fps > 0 && now - fpsSampleNanos >= 1_000_000_000L) {
            fpsSampleNanos = now;
            fpsTotal += fps;
            fpsSamples++;
        }

        double average = fpsSamples == 0 ? fps : (double) fpsTotal / fpsSamples;
        return new Entry("FPS: ", Component.literal(String.valueOf(fps)), quarter(fps, average));
    }

    private static int quarter(double value, double max) {
        return Math.clamp((int) Math.ceil(value / Math.max(1.0, max) * 4) - 1, 0, 3);
    }

    private static Entry version() {
        return entry("Version: ", SharedConstants.getCurrentVersion().name());
    }

    private static Entry difficulty() {
        Minecraft client = Minecraft.getInstance();
        return unavailable(client) ? null : new Entry("Difficulty: ", client.level.getDifficulty().getDisplayName());
    }

    private static Entry speed() {
        Minecraft client = Minecraft.getInstance();

        if (unavailable(client)) {
            return null;
        }

        double x = client.player.getX() - client.player.xo;
        double y = client.player.getY() - client.player.yo;
        double z = client.player.getZ() - client.player.zo;
        return entry("Speed: ", String.format(Locale.ROOT, "%.1f m/s", Math.sqrt(x * x + y * y + z * z) * 20));
    }

    private static Entry tps() {
        Minecraft client = Minecraft.getInstance();

        if (unavailable(client)) {
            return null;
        }

        double target = client.level.tickRateManager().tickrate();
        IntegratedServer server = client.getSingleplayerServer();
        double value;

        if (server != null) {
            value = Math.min(target, 1_000_000_000.0 / Math.max(1L, server.getAverageTickTimeNanos()));
        } else {
            long now = System.nanoTime();
            long gameTime = client.level.getGameTime();

            if (tpsSampleNanos == 0L || gameTime < tpsSampleTicks) {
                tpsSampleNanos = now;
                tpsSampleTicks = gameTime;
            } else if (now - tpsSampleNanos >= 1_000_000_000L) {
                tpsEstimate = (gameTime - tpsSampleTicks) * 1_000_000_000.0 / (now - tpsSampleNanos);
                tpsSampleNanos = now;
                tpsSampleTicks = gameTime;
            }

            if (tpsEstimate < 0) {
                return entry("TPS: ", "...");
            }

            value = Math.min(target, tpsEstimate);
        }

        return new Entry("TPS: ", Component.literal(String.format(Locale.ROOT, "%.1f", value)), quarter(value, target));
    }

    private static Entry target() {
        Minecraft client = Minecraft.getInstance();

        if (unavailable(client) || client.showOnlyReducedInfo()) {
            return null;
        }

        HitResult hit = client.hitResult;
        Component name = Component.literal("Nothing");

        if (hit instanceof EntityHitResult entity) {
            name = entity.getEntity().getType().getDescription();
        } else if (hit instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK) {
            name = client.level.getBlockState(block.getBlockPos()).getBlock().getName();
        }

        return new Entry("Looking at: ", name);
    }

    private static Entry entities() {
        Minecraft client = Minecraft.getInstance();

        if (unavailable(client)) {
            return null;
        }

        Entity viewer = client.getCameraEntity() == null ? client.player : client.getCameraEntity();
        Vec3 origin = viewer.getEyePosition();
        Vec3 look = viewer.getLookAngle();
        double aspect = (double) client.getWindow().getWidth() / Math.max(1, client.getWindow().getHeight());
        double halfDiagonal = Math.atan(Math.tan(Math.toRadians(client.options.fov().get()) / 2) * Math.sqrt(1 + aspect * aspect));
        double minDot = Math.cos(halfDiagonal);
        boolean firstPerson = client.options.getCameraType().isFirstPerson();
        int rendered = 0;

        for (Entity entity : client.level.entitiesForRendering()) {
            if ((entity == viewer && firstPerson) || !entity.shouldRender(origin.x, origin.y, origin.z)) {
                continue;
            }

            Vec3 offset = entity.getBoundingBox().getCenter().subtract(origin);
            double length = offset.length();

            if (length < 1.0 || offset.dot(look) / length >= minDot) {
                rendered++;
            }
        }

        return entry("Entities: ", rendered + "/" + client.level.getEntityCount());
    }
}