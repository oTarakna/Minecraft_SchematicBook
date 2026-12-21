package com.schematiccabook;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class SchematicBookConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path CONFIG_PATH = FabricLoader.getInstance()
			.getConfigDir()
			.resolve(SchematicBookMod.MOD_ID + ".json");

	private static SchematicBookConfig instance = new SchematicBookConfig();

	public String packSymbol = "▣";
	public int maxCharsPerLine = 19;
	public int maxLinesPerPage = 14;
	public int maxPages = 100;

	public static SchematicBookConfig get() {
		return instance;
	}

	public static void load() {
		if (Files.exists(CONFIG_PATH)) {
			try {
				String json = Files.readString(CONFIG_PATH, StandardCharsets.UTF_8);
				SchematicBookConfig loaded = GSON.fromJson(json, SchematicBookConfig.class);
				if (loaded != null) {
					if (loaded.packSymbol == null || loaded.packSymbol.isEmpty()) {
						loaded.packSymbol = "▣";
					}
					if (loaded.maxCharsPerLine < 10) {
						loaded.maxCharsPerLine = 19;
					}
					if (loaded.maxLinesPerPage < 2) {
						loaded.maxLinesPerPage = 14;
					}
					if (loaded.maxPages < 1 || loaded.maxPages > 100) {
						loaded.maxPages = 100;
					}
					instance = loaded;
				}
			} catch (Exception e) {
				SchematicBookMod.LOGGER.warn("Failed to read config {}, using defaults", CONFIG_PATH, e);
				instance = new SchematicBookConfig();
			}
		} else {
			save();
		}
	}

	public static void save() {
		try {
			Files.createDirectories(CONFIG_PATH.getParent());
			Files.writeString(CONFIG_PATH, GSON.toJson(instance), StandardCharsets.UTF_8);
		} catch (IOException e) {
			SchematicBookMod.LOGGER.warn("Failed to write config {}", CONFIG_PATH, e);
		}
	}
}
