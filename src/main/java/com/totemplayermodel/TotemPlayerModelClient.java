package com.totemplayermodel;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.totemplayermodel.config.TotemConfig;
import com.totemplayermodel.config.TotemConfigScreen;
import com.totemplayermodel.config.TotemStyle;
import com.totemplayermodel.skin.TotemSkinResolver;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class TotemPlayerModelClient implements ClientModInitializer {
	private static KeyMapping cycleStyleKey;
	private static KeyMapping openConfigKey;

	@Override
	public void onInitializeClient() {
		TotemConfig.get();

		cycleStyleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.totemplayermodel.cycle_style",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_K,
			KeyMapping.Category.register(Identifier.fromNamespaceAndPath("totemplayermodel", "controls"))
		));

		openConfigKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.totemplayermodel.open_config",
			InputConstants.Type.KEYSYM,
			InputConstants.UNKNOWN.getValue(),
			KeyMapping.Category.register(Identifier.fromNamespaceAndPath("totemplayermodel", "controls"))
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (cycleStyleKey.consumeClick()) {
				TotemConfig config = TotemConfig.get();
				config.style = config.style.next();
				config.save();
				if (client.player != null) {
					client.player.displayClientMessage(
						Component.translatable("totemplayermodel.message.style_changed", config.style.getDisplayName()),
						true
					);
				}
			}

			while (openConfigKey.consumeClick()) {
				client.setScreen(new TotemConfigScreen(client.screen));
			}
		});

		registerCommands();
	}

	private static void registerCommands() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			dispatcher.register(ClientCommandManager.literal("totemmodel")
				.executes(ctx -> {
					Minecraft mc = Minecraft.getInstance();
					mc.execute(() -> mc.setScreen(new TotemConfigScreen(mc.screen)));
					return 1;
				})
				.then(ClientCommandManager.literal("config")
					.executes(ctx -> {
						Minecraft mc = Minecraft.getInstance();
						mc.execute(() -> mc.setScreen(new TotemConfigScreen(mc.screen)));
						return 1;
					})
				)
				.then(ClientCommandManager.literal("style")
					.then(ClientCommandManager.literal("player")
						.executes(ctx -> setStyle(ctx.getSource(), TotemStyle.PLAYER_MODEL)))
					.then(ClientCommandManager.literal("plushie")
						.executes(ctx -> setStyle(ctx.getSource(), TotemStyle.PLUSHIE)))
					.then(ClientCommandManager.literal("vanilla")
						.executes(ctx -> setStyle(ctx.getSource(), TotemStyle.VANILLA)))
				)
				.then(ClientCommandManager.literal("nick")
					.then(ClientCommandManager.literal("auto")
						.executes(ctx -> {
							TotemConfig config = TotemConfig.get();
							config.nicknameOverride = "";
							config.save();
							ctx.getSource().sendFeedback(Component.translatable("totemplayermodel.message.nick_auto"));
							return 1;
						})
					)
					.then(ClientCommandManager.argument("username", StringArgumentType.word())
						.executes(ctx -> {
							String username = StringArgumentType.getString(ctx, "username");
							TotemConfig config = TotemConfig.get();
							config.nicknameOverride = username;
							config.save();
							ctx.getSource().sendFeedback(Component.translatable("totemplayermodel.message.nick_set", username));
							return 1;
						})
					)
				)
				.then(ClientCommandManager.literal("rename")
					.then(ClientCommandManager.literal("on")
						.executes(ctx -> setRenameLookup(ctx.getSource(), true)))
					.then(ClientCommandManager.literal("off")
						.executes(ctx -> setRenameLookup(ctx.getSource(), false)))
				)
				.then(ClientCommandManager.literal("refresh")
					.executes(ctx -> {
						TotemSkinResolver.clearCache();
						ctx.getSource().sendFeedback(Component.translatable("totemplayermodel.message.cache_cleared"));
						return 1;
					})
				)
			);
		});
	}

	private static int setStyle(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source, TotemStyle style) {
		TotemConfig config = TotemConfig.get();
		config.style = style;
		config.save();
		source.sendFeedback(Component.translatable("totemplayermodel.message.style_changed", style.getDisplayName()));
		return 1;
	}

	private static int setRenameLookup(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source, boolean enabled) {
		TotemConfig config = TotemConfig.get();
		config.useCustomItemName = enabled;
		config.save();
		source.sendFeedback(Component.translatable(
			"totemplayermodel.message.rename_toggled",
			enabled ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF
		));
		return 1;
	}
}
