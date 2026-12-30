package dev.realisticphysics;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Registers the continuous water-surface renderer and its in-game settings. */
public final class WaterWaveManager {
    private static KeyBinding settingsKey;

    private WaterWaveManager() {
    }

    public static void register() {
        WaterWaveSettings.load();
        WaterSurfaceRenderer.register();

        settingsKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.realisticphysics.water_settings",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_K,
                "category.realisticphysics.main"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            WaterSurfaceRenderer.tick(client);
            if (settingsKey.wasPressed() && client.player != null) {
                client.setScreen(new WaterWavesScreen(client.currentScreen));
            }
        });

        RealisticPhysics.LOGGER.info("Continuous animated water surfaces and in-game wave settings initialized.");
    }
}
