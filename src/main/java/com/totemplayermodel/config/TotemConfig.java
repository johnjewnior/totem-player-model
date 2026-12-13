package com.totemplayermodel.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public class TotemConfig {
	private static final Logger LOGGER = LoggerFactory.getLogger("totemplayermodel");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("totemplayermodel.json");

	private static TotemConfig instance;

	public TotemStyle style = TotemStyle.PLAYER_MODEL;
	public boolean useCustomItemName = true;
	public String nicknameOverride = "";
	public float scale = 1.0f;
	public boolean showOuterLayers = true;
	public boolean renderInGui = true;

	public static TotemConfig get() {
		if (instance == null) {
			instance = load();
		}
		return instance;
	}

	public static TotemConfig load() {
		if (Files.exists(CONFIG_PATH)) {
			try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
				TotemConfig loaded = GSON.fromJson(reader, TotemConfig.class);
				if (loaded != null) {
					loaded.sanitize();
					return loaded;
				}
			} catch (Exception e) {
				LOGGER.warn("Failed to load totemplayermodel config, using defaults", e);
			}
		}
		TotemConfig defaults = new TotemConfig();
		defaults.save();
		return defaults;
	}

	public void sanitize() {
		if (style == null) {
			style = TotemStyle.PLAYER_MODEL;
		}
		if (nicknameOverride == null) {
			nicknameOverride = "";
		} else {
			nicknameOverride = nicknameOverride.trim();
		}
		if (Float.isNaN(scale) || Float.isInfinite(scale)) {
			scale = 1.0f;
		}
		scale = Math.max(0.5f, Math.min(2.0f, scale));
	}

	public void save() {
		sanitize();
		try {
			Files.createDirectories(CONFIG_PATH.getParent());
			try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
				GSON.toJson(this, writer);
			}
		} catch (IOException e) {
			LOGGER.error("Failed to save totemplayermodel config", e);
		}
	}
}
