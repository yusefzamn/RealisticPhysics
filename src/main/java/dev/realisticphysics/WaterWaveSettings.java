package dev.realisticphysics;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Persistent client-side controls for the animated water surface. */
public final class WaterWaveSettings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("realisticphysics-waves.json");

    public static boolean enabled = true;
    public static double amplitude = 0.045;
    public static double speed = 0.85;
    public static double wavelength = 7.0;
    public static int renderRadius = 12;
    public static int detail = 2;

    private WaterWaveSettings() {
    }

    public static void load() {
        if (!Files.exists(FILE)) {
            save();
            return;
        }

        try (Reader reader = Files.newBufferedReader(FILE)) {
            ConfigData data = GSON.fromJson(reader, ConfigData.class);
            if (data != null) {
                enabled = data.enabled;
                amplitude = clamp(data.amplitude, 0.005, 0.09);
                speed = clamp(data.speed, 0.1, 2.5);
                wavelength = clamp(data.wavelength, 2.5, 18.0);
                renderRadius = (int) Math.round(clamp(data.renderRadius, 6, 18));
                detail = (int) Math.round(clamp(data.detail, 1, 4));
            }
        } catch (Exception exception) {
            RealisticPhysics.LOGGER.warn("Could not read water-wave settings; defaults will be used.", exception);
        }
    }

    public static void save() {
        ConfigData data = new ConfigData();
        data.enabled = enabled;
        data.amplitude = amplitude;
        data.speed = speed;
        data.wavelength = wavelength;
        data.renderRadius = renderRadius;
        data.detail = detail;

        try {
            Files.createDirectories(FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(FILE)) {
                GSON.toJson(data, writer);
            }
        } catch (Exception exception) {
            RealisticPhysics.LOGGER.warn("Could not save water-wave settings.", exception);
        }
    }

    public static void reset() {
        enabled = true;
        amplitude = 0.045;
        speed = 0.85;
        wavelength = 7.0;
        renderRadius = 12;
        detail = 2;
    }

    private static double clamp(double value, double min, double max) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return min;
        return Math.max(min, Math.min(max, value));
    }

    private static final class ConfigData {
        boolean enabled = true;
        double amplitude = 0.045;
        double speed = 0.85;
        double wavelength = 7.0;
        int renderRadius = 12;
        int detail = 2;
    }
}
