package net.electricdog.relativehud;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public class RelativeHudClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("relativehud", "coordinates"), RelativeHudClient::draw);
    }

    private static void draw(GuiGraphicsExtractor graphics, DeltaTracker tickCounter) {
        Minecraft client = Minecraft.getInstance();

        if (client.player == null || client.showOnlyReducedInfo()) {
            return;
        }

        String text = "X: " + client.player.getBlockX() + "  Y: " + client.player.getBlockY() + "  Z: " + client.player.getBlockZ();
        int left = 4;
        int top = 4;
        int width = client.font.width(text) + 12;
        int height = 20;

        graphics.fill(left, top, left + width, top + height, 0x90000000);
        graphics.centeredText(client.font, text, left + width / 2, top + (height - client.font.lineHeight) / 2 + 1, 0xFFFFFFFF);
    }
}