package net.electricdog.relativehud;

import com.mojang.brigadier.Command;
import net.electricdog.relativehud.editor.HudEditorScreen;
import net.electricdog.relativehud.hud.Hud;
import net.electricdog.relativehud.hud.Layouts;
import net.electricdog.relativehud.hud.Pickups;
import net.electricdog.relativehud.slide.SlideType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public class RelativeHudClient implements ClientModInitializer {
    public static final Hud HUD = new Hud();
    public static Layouts layouts;

    @Override
    public void onInitializeClient() {
        layouts = new Layouts(HUD);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("relativehud", "hud"), (graphics, tickCounter) -> {
            SlideType.sampleClicks();
            HUD.draw(graphics);
        });
        ClientTickEvents.END_CLIENT_TICK.register(Pickups::tick);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> SlideType.resetPlayTime());

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(ClientCommands.literal("relativehud").executes(context -> {
            Minecraft client = Minecraft.getInstance();
            client.execute(() -> client.gui.setScreen(new HudEditorScreen()));
            return Command.SINGLE_SUCCESS;
        })));
    }
}