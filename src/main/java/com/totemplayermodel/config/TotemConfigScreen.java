package com.totemplayermodel.config;

import com.totemplayermodel.skin.TotemSkinResolver;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public class TotemConfigScreen extends Screen {
	private final Screen parent;

	private TotemStyle workingStyle;
	private boolean workingUseCustomName;
	private boolean workingOuterLayers;
	private boolean workingRenderInGui;
	private float workingScale;
	private String workingNickname;

	private EditBox nicknameBox;

	public TotemConfigScreen(Screen parent) {
		super(Component.translatable("totemplayermodel.config.title"));
		this.parent = parent;
		TotemConfig config = TotemConfig.get();
		this.workingStyle = config.style;
		this.workingUseCustomName = config.useCustomItemName;
		this.workingOuterLayers = config.showOuterLayers;
		this.workingRenderInGui = config.renderInGui;
		this.workingScale = config.scale;
		this.workingNickname = config.nicknameOverride != null ? config.nicknameOverride : "";
	}

	@Override
	protected void init() {
		int centerX = this.width / 2;
		int buttonWidth = 220;
		int leftX = centerX - buttonWidth / 2;
		int y = 40;
		int row = 24;

		this.addRenderableWidget(Button.builder(getStyleLabel(), button -> {
			workingStyle = workingStyle.next();
			button.setMessage(getStyleLabel());
		}).bounds(leftX, y, buttonWidth, 20).build());
		y += row;

		this.addRenderableWidget(Button.builder(getUseCustomNameLabel(), button -> {
			workingUseCustomName = !workingUseCustomName;
			button.setMessage(getUseCustomNameLabel());
		}).bounds(leftX, y, buttonWidth, 20).build());
		y += row;

		this.addRenderableWidget(Button.builder(getOuterLayersLabel(), button -> {
			workingOuterLayers = !workingOuterLayers;
			button.setMessage(getOuterLayersLabel());
		}).bounds(leftX, y, buttonWidth, 20).build());
		y += row;

		this.addRenderableWidget(Button.builder(getRenderInGuiLabel(), button -> {
			workingRenderInGui = !workingRenderInGui;
			button.setMessage(getRenderInGuiLabel());
		}).bounds(leftX, y, buttonWidth, 20).build());
		y += row;

		this.addRenderableWidget(new ScaleSlider(leftX, y, buttonWidth, 20, workingScale));
		y += row + 12;

		this.nicknameBox = new EditBox(
			this.font,
			leftX,
			y,
			buttonWidth,
			20,
			Component.translatable("totemplayermodel.config.nickname_override")
		);
		this.nicknameBox.setMaxLength(16);
		this.nicknameBox.setValue(workingNickname);
		this.nicknameBox.setResponder(value -> workingNickname = value);
		this.addRenderableWidget(this.nicknameBox);
		y += row + 4;

		this.addRenderableWidget(Button.builder(
			Component.translatable("totemplayermodel.config.clear_cache"),
			button -> TotemSkinResolver.clearCache()
		).bounds(leftX, y, buttonWidth, 20).build());
		y += row + 8;

		int halfWidth = (buttonWidth - 8) / 2;
		this.addRenderableWidget(Button.builder(
			Component.translatable("totemplayermodel.config.done"),
			button -> {
				saveAndClose();
			}
		).bounds(leftX, y, halfWidth, 20).build());

		this.addRenderableWidget(Button.builder(
			Component.translatable("totemplayermodel.config.cancel"),
			button -> this.onClose()
		).bounds(leftX + halfWidth + 8, y, halfWidth, 20).build());
	}

	private Component getStyleLabel() {
		return Component.translatable("totemplayermodel.config.style", workingStyle.getDisplayName());
	}

	private Component getUseCustomNameLabel() {
		return Component.translatable(
			"totemplayermodel.config.use_custom_name",
			workingUseCustomName ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF
		);
	}

	private Component getOuterLayersLabel() {
		return Component.translatable(
			"totemplayermodel.config.outer_layers",
			workingOuterLayers ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF
		);
	}

	private Component getRenderInGuiLabel() {
		return Component.translatable(
			"totemplayermodel.config.render_in_gui",
			workingRenderInGui ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF
		);
	}

	private void saveAndClose() {
		TotemConfig config = TotemConfig.get();
		config.style = workingStyle;
		config.useCustomItemName = workingUseCustomName;
		config.showOuterLayers = workingOuterLayers;
		config.renderInGui = workingRenderInGui;
		config.scale = workingScale;
		config.nicknameOverride = workingNickname != null ? workingNickname.trim() : "";
		config.save();
		onClose();
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		super.render(guiGraphics, mouseX, mouseY, partialTick);
		guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, 16, 0xFFFFFF);
		if (this.nicknameBox != null) {
			guiGraphics.drawString(
				this.font,
				Component.translatable("totemplayermodel.config.nickname_override"),
				this.nicknameBox.getX(),
				this.nicknameBox.getY() - 10,
				0xA0A0A0
			);
		}
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) {
			this.minecraft.setScreen(this.parent);
		}
	}

	private final class ScaleSlider extends AbstractSliderButton {
		private static final float MIN_SCALE = 0.5f;
		private static final float MAX_SCALE = 2.0f;

		ScaleSlider(int x, int y, int width, int height, float currentScale) {
			super(x, y, width, height, Component.empty(), (currentScale - MIN_SCALE) / (MAX_SCALE - MIN_SCALE));
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			int percent = Math.round(workingScale * 100.0f);
			setMessage(Component.translatable("totemplayermodel.config.scale", percent));
		}

		@Override
		protected void applyValue() {
			float raw = MIN_SCALE + (float) this.value * (MAX_SCALE - MIN_SCALE);
			workingScale = Math.round(raw * 20.0f) / 20.0f;
		}
	}
}
