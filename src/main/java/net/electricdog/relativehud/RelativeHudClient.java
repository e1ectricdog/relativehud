package net.electricdog.relativehud;

import com.mojang.brigadier.Command;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class RelativeHudClient implements ClientModInitializer {
    public static final int GRID = 5;
    public static final int HEIGHT = 20;
    public static final int BACKGROUND = 0x90000000;
    public static int x = GRID;
    public static int y = GRID;
    public static boolean colorful;

    @Override
    public void onInitializeClient() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("relativehud", "coordinates"), RelativeHudClient::draw);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(ClientCommands.literal("relativehud").executes(context -> {
            Minecraft client = Minecraft.getInstance();
            client.execute(() -> client.gui.setScreen(new HudEditorScreen()));
            return Command.SINGLE_SUCCESS;
        })));
    }

    public static Component text() {
        Minecraft client = Minecraft.getInstance();

        if (client.player == null || client.showOnlyReducedInfo()) {
            return null;
        }

        return Component.empty().append(part("X: " + client.player.getBlockX() + "  ", 0xFF5555)).append(part("Y: " + client.player.getBlockY() + "  ", 0x55FF55)).append(part("Z: " + client.player.getBlockZ(), 0x5555FF));
    }

    private static Component part(String text, int color) {
        return colorful ? Component.literal(text).withColor(color) : Component.literal(text);
    }

    public static int width(Component text) {
        return Minecraft.getInstance().font.width(text) + 12;
    }

    public static int clamp(int value, int max) {
        return Math.clamp(value, 0, Math.max(0, max));
    }

    private static void draw(GuiGraphicsExtractor graphics, DeltaTracker tickCounter) {
        Component text = text();

        if (text == null) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        int width = width(text);

        int left = clamp(x, graphics.guiWidth() - width);
        int top = clamp(y, graphics.guiHeight() - HEIGHT);

        graphics.fill(left, top, left + width, top + HEIGHT, BACKGROUND);
        graphics.centeredText(client.font, text, left + width / 2, top + (HEIGHT - client.font.lineHeight) / 2 + 1, 0xFFFFFFFF);
    }
}