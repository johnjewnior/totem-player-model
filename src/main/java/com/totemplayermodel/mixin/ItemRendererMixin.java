package com.totemplayermodel.mixin;

import com.totemplayermodel.config.TotemConfig;
import com.totemplayermodel.config.TotemStyle;
import com.totemplayermodel.render.TotemModelRenderer;
import com.totemplayermodel.skin.TotemSkinResolver;
import net.minecraft.world.level.Level;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemModelResolver.class)
public class ItemRendererMixin {
	@Inject(method = "appendItemLayers", at = @At("HEAD"), cancellable = true)
	private void totemplayermodel$renderTotem(
		ItemStackRenderState renderState,
		ItemStack stack,
		ItemDisplayContext displayContext,
		Level level,
		ItemOwner owner,
		int seed,
		CallbackInfo ci
	) {
		if (stack.isEmpty() || !stack.is(Items.TOTEM_OF_UNDYING)) return;
		if (displayContext == ItemDisplayContext.GUI && !TotemConfig.get().renderInGui) return;

		TotemSkinResolver.ResolvedTotem resolved = TotemSkinResolver.resolve(stack);
		if (resolved.style() == TotemStyle.VANILLA) return;

		renderState.appendModelIdentityElement(TotemModelRenderer.INSTANCE);
		renderState.appendModelIdentityElement(resolved);
		ItemStackRenderState.LayerRenderState layer = renderState.newLayer();
		layer.setupSpecialModel(TotemModelRenderer.INSTANCE, resolved);
		layer.setExtents(TotemModelRenderer.EXTENTS);
		if (displayContext == ItemDisplayContext.GUI) layer.setUsesBlockLight(false);
		ci.cancel();
	}
}
