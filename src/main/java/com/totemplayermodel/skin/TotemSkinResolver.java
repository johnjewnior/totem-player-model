package com.totemplayermodel.skin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.totemplayermodel.config.TotemConfig;
import com.totemplayermodel.config.TotemStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

public final class TotemSkinResolver {
	private static final Logger LOGGER = LoggerFactory.getLogger("totemplayermodel");
	private static final Pattern VALID_USERNAME = Pattern.compile("^[a-zA-Z0-9_]{3,16}$");
	private static final long FAILURE_RETRY_MS = 5 * 60 * 1000L;

	private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
		.connectTimeout(Duration.ofSeconds(5))
		.build();

	private static final ExecutorService FETCH_EXECUTOR = Executors.newFixedThreadPool(2, runnable -> {
		Thread t = new Thread(runnable, "TotemPlayerModel-SkinFetcher");
		t.setDaemon(true);
		return t;
	});

	private static final Map<String, CacheEntry> SKIN_CACHE = new ConcurrentHashMap<>();

	public record ResolvedTotem(TotemStyle style, Identifier skinTexture, boolean slim) {}

	private static final class CacheEntry {
		volatile PlayerSkin skin;
		volatile boolean loading;
		volatile long failedAtMs;
	}

	private TotemSkinResolver() {}

	public static ResolvedTotem resolve(ItemStack stack) {
		TotemConfig config = TotemConfig.get();
		TotemStyle style = config.style;
		String targetNickname = null;

		if (config.useCustomItemName && stack != null && stack.has(DataComponents.CUSTOM_NAME)) {
			Component customName = stack.get(DataComponents.CUSTOM_NAME);
			if (customName != null) {
				String raw = ChatFormatting.stripFormatting(customName.getString());
				if (raw != null) {
					ParsedName parsed = parseCustomName(raw.trim(), style);
					style = parsed.style;
					targetNickname = parsed.nickname;
				}
			}
		}

		if (style == TotemStyle.VANILLA) {
			return new ResolvedTotem(TotemStyle.VANILLA, DefaultPlayerSkin.getDefaultTexture(), false);
		}

		if (targetNickname == null) {
			if (config.nicknameOverride != null && !config.nicknameOverride.isBlank()) {
				targetNickname = config.nicknameOverride.trim();
			} else {
				targetNickname = getLocalPlayerName();
			}
		}

		PlayerSkin skin = resolveSkinForNickname(targetNickname);
		boolean slim = skin.model() == PlayerModelType.SLIM;
		return new ResolvedTotem(style, skin.body().texturePath(), slim);
	}

	private record ParsedName(TotemStyle style, String nickname) {}

	private static ParsedName parseCustomName(String raw, TotemStyle defaultStyle) {
		if (raw.isEmpty()) {
			return new ParsedName(defaultStyle, null);
		}

		TotemStyle resolvedStyle = defaultStyle;
		String candidate = raw;
		String lower = raw.toLowerCase(Locale.ROOT);

		if (lower.endsWith("_model")) {
			resolvedStyle = TotemStyle.PLAYER_MODEL;
			candidate = raw.substring(0, raw.length() - "_model".length()).trim();
		} else if (lower.endsWith("_plushie")) {
			resolvedStyle = TotemStyle.PLUSHIE;
			candidate = raw.substring(0, raw.length() - "_plushie".length()).trim();
		} else if (lower.endsWith("_plush")) {
			resolvedStyle = TotemStyle.PLUSHIE;
			candidate = raw.substring(0, raw.length() - "_plush".length()).trim();
		} else if (lower.endsWith("_vanilla")) {
			resolvedStyle = TotemStyle.VANILLA;
			candidate = raw.substring(0, raw.length() - "_vanilla".length()).trim();
		}

		// Handle trailing underscore rule from Totem Player Model pack (e.g. Fostik_ -> Fostik_Model)
		if (VALID_USERNAME.matcher(candidate).matches()) {
			return new ParsedName(resolvedStyle, candidate);
		}
		if (VALID_USERNAME.matcher(candidate + "_").matches() && !candidate.isEmpty()) {
			return new ParsedName(resolvedStyle, candidate + "_");
		}
		return new ParsedName(resolvedStyle, null);
	}

	private static String getLocalPlayerName() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			return mc.player.getGameProfile().name();
		}
		if (mc.getUser() != null) {
			return mc.getUser().getName();
		}
		return "Steve";
	}

	private static PlayerSkin resolveSkinForNickname(String nickname) {
		Minecraft mc = Minecraft.getInstance();
		if (nickname == null || nickname.isBlank()) {
			return getLocalFallbackSkin(mc, "Steve");
		}

		String key = nickname.toLowerCase(Locale.ROOT);

		// 1. Check local player directly if nickname matches and they have a custom (non-default) skin
		AbstractClientPlayer localPlayer = mc.player;
		if (localPlayer != null && localPlayer.getGameProfile().name().equalsIgnoreCase(nickname)) {
			PlayerSkin localSkin = localPlayer.getSkin();
			if (isCustomSkin(localSkin)) {
				return localSkin;
			}
		}

		// 2. Check online players in the current server tab list
		ClientPacketListener connection = mc.getConnection();
		if (connection != null) {
			for (PlayerInfo info : connection.getOnlinePlayers()) {
				GameProfile profile = info.getProfile();
				if (profile != null && profile.name() != null && profile.name().equalsIgnoreCase(nickname)) {
					PlayerSkin infoSkin = info.getSkin();
					if (isCustomSkin(infoSkin)) {
						return infoSkin;
					}
				}
			}
		}

		// 3. Check async Mojang lookup cache
		CacheEntry entry = SKIN_CACHE.computeIfAbsent(key, k -> new CacheEntry());
		if (entry.skin != null) {
			return entry.skin;
		}

		if (VALID_USERNAME.matcher(nickname).matches()) {
			long now = System.currentTimeMillis();
			if (!entry.loading && (entry.failedAtMs == 0L || now - entry.failedAtMs > FAILURE_RETRY_MS)) {
				synchronized (entry) {
					if (!entry.loading && entry.skin == null && (entry.failedAtMs == 0L || now - entry.failedAtMs > FAILURE_RETRY_MS)) {
						entry.loading = true;
						fetchMojangSkinAsync(nickname, entry);
					}
				}
			}
		}

		return getLocalFallbackSkin(mc, nickname);
	}

	private static boolean isCustomSkin(PlayerSkin skin) {
		if (skin == null || skin.body().texturePath() == null) {
			return false;
		}
		// Default skins live under textures/entity/player/wide/... or slim/...
		// Custom skins loaded by SkinManager live under skins/<hash>
		return !skin.body().texturePath().getPath().startsWith("textures/entity/player/");
	}

	private static PlayerSkin getLocalFallbackSkin(Minecraft mc, String nickname) {
		if (mc.player != null && mc.player.getGameProfile().name().equalsIgnoreCase(nickname)) {
			return mc.player.getSkin();
		}
		return DefaultPlayerSkin.get(UUIDUtil.createOfflinePlayerUUID(nickname));
	}

	private static void fetchMojangSkinAsync(String username, CacheEntry entry) {
		CompletableFuture.runAsync(() -> {
			try {
				String encoded = URLEncoder.encode(username, StandardCharsets.UTF_8);
				HttpRequest profileReq = HttpRequest.newBuilder()
					.uri(URI.create("https://api.mojang.com/users/profiles/minecraft/" + encoded))
					.timeout(Duration.ofSeconds(6))
					.GET()
					.build();

				HttpResponse<String> profileResp = HTTP_CLIENT.send(profileReq, HttpResponse.BodyHandlers.ofString());
				if (profileResp.statusCode() != 200 || profileResp.body() == null || profileResp.body().isBlank()) {
					entry.failedAtMs = System.currentTimeMillis();
					entry.loading = false;
					return;
				}

				JsonObject profileJson = JsonParser.parseString(profileResp.body()).getAsJsonObject();
				String rawId = profileJson.get("id").getAsString();
				String canonicalName = profileJson.has("name") ? profileJson.get("name").getAsString() : username;
				UUID uuid = parseUndashedUuid(rawId);

				HttpRequest sessionReq = HttpRequest.newBuilder()
					.uri(URI.create("https://sessionserver.mojang.com/session/minecraft/profile/" + rawId + "?unsigned=false"))
					.timeout(Duration.ofSeconds(6))
					.GET()
					.build();

				HttpResponse<String> sessionResp = HTTP_CLIENT.send(sessionReq, HttpResponse.BodyHandlers.ofString());
				if (sessionResp.statusCode() != 200 || sessionResp.body() == null || sessionResp.body().isBlank()) {
					entry.failedAtMs = System.currentTimeMillis();
					entry.loading = false;
					return;
				}

				JsonObject sessionJson = JsonParser.parseString(sessionResp.body()).getAsJsonObject();
				GameProfile gameProfile = new GameProfile(uuid, canonicalName);

				if (sessionJson.has("properties") && sessionJson.get("properties").isJsonArray()) {
					JsonArray properties = sessionJson.getAsJsonArray("properties");
					for (JsonElement elem : properties) {
						JsonObject propObj = elem.getAsJsonObject();
						String propName = propObj.get("name").getAsString();
						String propValue = propObj.get("value").getAsString();
						String propSignature = propObj.has("signature") && !propObj.get("signature").isJsonNull()
							? propObj.get("signature").getAsString()
							: null;
						gameProfile.properties().put(propName, new Property(propName, propValue, propSignature));
					}
				}

				Minecraft mc = Minecraft.getInstance();
				mc.execute(() -> {
					mc.getSkinManager().get(gameProfile).whenComplete((loadedSkin, throwable) -> {
						if (throwable == null && loadedSkin != null && loadedSkin.isPresent()) {
							entry.skin = loadedSkin.get();
							entry.failedAtMs = 0L;
						} else {
							entry.failedAtMs = System.currentTimeMillis();
						}
						entry.loading = false;
					});
				});
			} catch (Exception e) {
				LOGGER.debug("Failed to fetch Mojang skin for '{}': {}", username, e.getMessage());
				entry.failedAtMs = System.currentTimeMillis();
				entry.loading = false;
			}
		}, FETCH_EXECUTOR);
	}

	private static UUID parseUndashedUuid(String undashed) {
		String dashed = undashed.replaceFirst(
			"(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}+)",
			"$1-$2-$3-$4-$5"
		);
		return UUID.fromString(dashed);
	}

	public static void clearCache() {
		SKIN_CACHE.clear();
	}
}
