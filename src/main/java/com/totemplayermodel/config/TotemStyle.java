package com.totemplayermodel.config;

import net.minecraft.network.chat.Component;

public enum TotemStyle {
	PLAYER_MODEL("player_model", "totemplayermodel.style.player_model"),
	PLUSHIE("plushie", "totemplayermodel.style.plushie"),
	VANILLA("vanilla", "totemplayermodel.style.vanilla");

	private final String id;
	private final String translationKey;

	TotemStyle(String id, String translationKey) {
		this.id = id;
		this.translationKey = translationKey;
	}

	public String getId() {
		return id;
	}

	public Component getDisplayName() {
		return Component.translatable(translationKey);
	}

	public TotemStyle next() {
		TotemStyle[] values = values();
		return values[(ordinal() + 1) % values.length];
	}

	public static TotemStyle fromId(String id) {
		if (id == null) {
			return PLAYER_MODEL;
		}
		String normalized = id.trim().toLowerCase();
		return switch (normalized) {
			case "player", "player_model", "model", "standing" -> PLAYER_MODEL;
			case "plush", "plushie" -> PLUSHIE;
			case "vanilla", "off", "none", "default" -> VANILLA;
			default -> PLAYER_MODEL;
		};
	}
}
