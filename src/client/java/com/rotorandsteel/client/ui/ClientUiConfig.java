package com.rotorandsteel.client.ui;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Persisted client HUD & radar preferences saved to config/rotorandsteel-client.json.
 */
public final class ClientUiConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("RotorAndSteel/Config");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public HudTheme hudTheme = HudTheme.NVG_GREEN;
    public float radarZoom = 1.0f; // 0.5f, 1.0f, 1.5f
    public boolean showControlHints = true;
    public boolean showRadar = true;
    public boolean showPitchLadder = true;

    private static ClientUiConfig INSTANCE = new ClientUiConfig();

    public static ClientUiConfig get() {
        return INSTANCE;
    }

    public void cycleTheme() {
        this.hudTheme = this.hudTheme.next();
        save();
    }

    public void cycleRadarZoom() {
        if (radarZoom < 0.75f) radarZoom = 1.0f;
        else if (radarZoom < 1.25f) radarZoom = 1.5f;
        else radarZoom = 0.5f;
        save();
    }

    public void toggleControlHints() {
        this.showControlHints = !this.showControlHints;
        save();
    }

    public void toggleRadar() {
        this.showRadar = !this.showRadar;
        save();
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("rotorandsteel-client.json");
    }

    public static void load() {
        try {
            Path path = configPath();
            if (Files.exists(path)) {
                String json = Files.readString(path);
                ClientUiConfig loaded = GSON.fromJson(json, ClientUiConfig.class);
                if (loaded != null) {
                    if (loaded.hudTheme == null) loaded.hudTheme = HudTheme.NVG_GREEN;
                    if (loaded.radarZoom <= 0.1f) loaded.radarZoom = 1.0f;
                    INSTANCE = loaded;
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Could not read client config, using defaults.", e);
        }
    }

    public void save() {
        try {
            Path path = configPath();
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(this));
        } catch (Exception e) {
            LOGGER.warn("Could not save client config.", e);
        }
    }
}
