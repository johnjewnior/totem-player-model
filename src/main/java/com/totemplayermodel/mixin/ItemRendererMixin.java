package com.totemplayermodel.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.totemplayermodel.render.TotemModelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public class ItemRendererMixin {
	@Inject(
		method = "render(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V",
		at = @At("HEAD"),
		cancellable = true
	)
	private void totemplayermodel$renderTotem(
		ItemStack itemStack,
		ItemDisplayContext displayContext,
		boolean leftHand,
		PoseStack poseStack,
		MultiBufferSource bufferSource,
		int combinedLight,
		int combinedOverlay,
		BakedModel model,
		CallbackInfo ci
	) {
		if (!itemStack.isEmpty() && itemStack.is(Items.TOTEM_OF_UNDYING)) {
			if (TotemModelRenderer.render(itemStack, displayContext, leftHand, poseStack, bufferSource, combinedLight, combinedOverlay)) {
				ci.cancel();
			}
		}
	}
}
