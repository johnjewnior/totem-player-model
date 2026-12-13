package com.totemplayermodel.render;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.totemplayermodel.config.TotemConfig;
import com.totemplayermodel.config.TotemStyle;
import com.totemplayermodel.skin.TotemSkinResolver;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class TotemModelRenderer {
	private static ModelPart widePlayerRoot;
	private static ModelPart slimPlayerRoot;

	private TotemModelRenderer() {}

	private static ModelPart getRoot(boolean slim) {
		if (slim) {
			if (slimPlayerRoot == null) {
				slimPlayerRoot = LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, true), 64, 64).bakeRoot();
			}
			return slimPlayerRoot;
		} else {
			if (widePlayerRoot == null) {
				widePlayerRoot = LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot();
			}
			return widePlayerRoot;
		}
	}

	public static boolean render(
		ItemStack stack,
		ItemDisplayContext displayContext,
		boolean leftHand,
		PoseStack poseStack,
		MultiBufferSource bufferSource,
		int combinedLight,
		int combinedOverlay
	) {
		TotemConfig config = TotemConfig.get();
		if (displayContext == ItemDisplayContext.GUI && !config.renderInGui) {
			return false;
		}

		TotemSkinResolver.ResolvedTotem resolved = TotemSkinResolver.resolve(stack);
		if (resolved.style() == TotemStyle.VANILLA) {
			return false;
		}

		boolean isGui = displayContext == ItemDisplayContext.GUI;
		if (isGui) {
			Lighting.setupFor3DItems();
		}

		poseStack.pushPose();
		applyDisplayTransform(poseStack, displayContext, leftHand, resolved.style(), config.scale);

		// Convert from item space (+Y up) to entity model space (+Y down) while keeping determinant +1
		poseStack.scale(-1.0f, -1.0f, 1.0f);

		ModelPart root = getRoot(resolved.slim());
		VertexConsumer vertexConsumer = bufferSource.getBuffer(RenderType.entityTranslucent(resolved.skinTexture()));

		if (resolved.style() == TotemStyle.PLUSHIE) {
			renderPlushie(root, poseStack, vertexConsumer, combinedLight, combinedOverlay, config.showOuterLayers);
		} else {
			renderStandingPlayer(root, poseStack, vertexConsumer, combinedLight, combinedOverlay, config.showOuterLayers);
		}

		poseStack.popPose();

		if (isGui) {
			if (bufferSource instanceof MultiBufferSource.BufferSource immediate) {
				immediate.endBatch();
			}
			Lighting.setupForFlatItems();
		}

		return true;
	}

	private static void applyDisplayTransform(
		PoseStack poseStack,
		ItemDisplayContext context,
		boolean leftHand,
		TotemStyle style,
		float userScale
	) {
		boolean plushie = style == TotemStyle.PLUSHIE;
		float handSign = leftHand ? -1.0f : 1.0f;

		switch (context) {
			case GUI -> {
				poseStack.translate(0.0f, plushie ? -0.04f : -0.02f, 0.0f);
				poseStack.mulPose(Axis.XP.rotationDegrees(18.0f));
				poseStack.mulPose(Axis.YP.rotationDegrees(155.0f));
				float s = (plushie ? 0.62f : 0.44f) * userScale;
				poseStack.scale(s, s, s);
			}
			case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> {
				poseStack.translate(handSign * 0.08f, plushie ? 0.05f : 0.04f, -0.05f);
				poseStack.mulPose(Axis.YP.rotationDegrees(handSign * 145.0f));
				poseStack.mulPose(Axis.ZP.rotationDegrees(handSign * -8.0f));
				poseStack.mulPose(Axis.XP.rotationDegrees(6.0f));
				float s = (plushie ? 0.46f : 0.34f) * userScale;
				poseStack.scale(s, s, s);
			}
			case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> {
				poseStack.translate(0.0f, plushie ? 0.14f : 0.10f, 0.06f);
				poseStack.mulPose(Axis.XP.rotationDegrees(15.0f));
				poseStack.mulPose(Axis.YP.rotationDegrees(handSign * 15.0f));
				float s = (plushie ? 0.42f : 0.30f) * userScale;
				poseStack.scale(s, s, s);
			}
			case GROUND -> {
				poseStack.translate(0.0f, plushie ? 0.10f : 0.14f, 0.0f);
				poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
				float s = (plushie ? 0.46f : 0.34f) * userScale;
				poseStack.scale(s, s, s);
			}
			case FIXED -> {
				// Used by item frames AND the Totem of Undying activation animation!
				poseStack.translate(0.0f, plushie ? -0.02f : 0.0f, 0.0f);
				poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
				float s = (plushie ? 0.66f : 0.48f) * userScale;
				poseStack.scale(s, s, s);
			}
			case HEAD -> {
				poseStack.translate(0.0f, 0.55f, 0.0f);
				float s = (plushie ? 0.65f : 0.50f) * userScale;
				poseStack.scale(s, s, s);
			}
			default -> {
				poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
				float s = (plushie ? 0.50f : 0.38f) * userScale;
				poseStack.scale(s, s, s);
			}
		}
	}

	private static void renderStandingPlayer(
		ModelPart root,
		PoseStack poseStack,
		VertexConsumer consumer,
		int light,
		int overlay,
		boolean outerLayers
	) {
		poseStack.pushPose();
		// Center the 32-unit tall player (y = -8..24 -> midpoint y = +8 = 0.5 blocks)
		poseStack.translate(0.0f, -0.5f, 0.0f);

		ModelPart head = root.getChild("head");
		ModelPart hat = root.getChild("hat");
		ModelPart body = root.getChild("body");
		ModelPart jacket = root.getChild("jacket");
		ModelPart rightArm = root.getChild("right_arm");
		ModelPart rightSleeve = root.getChild("right_sleeve");
		ModelPart leftArm = root.getChild("left_arm");
		ModelPart leftSleeve = root.getChild("left_sleeve");
		ModelPart rightLeg = root.getChild("right_leg");
		ModelPart rightPants = root.getChild("right_pants");
		ModelPart leftLeg = root.getChild("left_leg");
		ModelPart leftPants = root.getChild("left_pants");

		resetPartPose(head, 0.0f, 0.0f, 0.0f);
		resetPartPose(hat, 0.0f, 0.0f, 0.0f);
		resetPartPose(body, 0.0f, 0.0f, 0.0f);
		resetPartPose(jacket, 0.0f, 0.0f, 0.0f);

		// Subtle heroic standing pose: arms slightly out
		resetPartPose(rightArm, 0.0f, 0.0f, 0.08f);
		resetPartPose(rightSleeve, 0.0f, 0.0f, 0.08f);
		resetPartPose(leftArm, 0.0f, 0.0f, -0.08f);
		resetPartPose(leftSleeve, 0.0f, 0.0f, -0.08f);

		resetPartPose(rightLeg, 0.0f, 0.0f, 0.0f);
		resetPartPose(rightPants, 0.0f, 0.0f, 0.0f);
		resetPartPose(leftLeg, 0.0f, 0.0f, 0.0f);
		resetPartPose(leftPants, 0.0f, 0.0f, 0.0f);

		head.render(poseStack, consumer, light, overlay);
		body.render(poseStack, consumer, light, overlay);
		rightArm.render(poseStack, consumer, light, overlay);
		leftArm.render(poseStack, consumer, light, overlay);
		rightLeg.render(poseStack, consumer, light, overlay);
		leftLeg.render(poseStack, consumer, light, overlay);

		if (outerLayers) {
			hat.render(poseStack, consumer, light, overlay);
			jacket.render(poseStack, consumer, light, overlay);
			rightSleeve.render(poseStack, consumer, light, overlay);
			leftSleeve.render(poseStack, consumer, light, overlay);
			rightPants.render(poseStack, consumer, light, overlay);
			leftPants.render(poseStack, consumer, light, overlay);
		}

		poseStack.popPose();
	}

	private static void renderPlushie(
		ModelPart root,
		PoseStack poseStack,
		VertexConsumer consumer,
		int light,
		int overlay,
		boolean outerLayers
	) {
		poseStack.pushPose();
		// Center the seated plushie vertically
		poseStack.translate(0.0f, -0.05f, 0.05f);

		ModelPart head = root.getChild("head");
		ModelPart hat = root.getChild("hat");
		ModelPart body = root.getChild("body");
		ModelPart jacket = root.getChild("jacket");
		ModelPart rightArm = root.getChild("right_arm");
		ModelPart rightSleeve = root.getChild("right_sleeve");
		ModelPart leftArm = root.getChild("left_arm");
		ModelPart leftSleeve = root.getChild("left_sleeve");
		ModelPart rightLeg = root.getChild("right_leg");
		ModelPart rightPants = root.getChild("right_pants");
		ModelPart leftLeg = root.getChild("left_leg");
		ModelPart leftPants = root.getChild("left_pants");

		// 1. Oversized cute chibi head
		poseStack.pushPose();
		poseStack.scale(1.12f, 1.12f, 1.12f);
		resetPartPose(head, 0.04f, 0.0f, 0.0f);
		resetPartPose(hat, 0.04f, 0.0f, 0.0f);
		head.render(poseStack, consumer, light, overlay);
		if (outerLayers) {
			hat.render(poseStack, consumer, light, overlay);
		}
		poseStack.popPose();

		// 2. Compact plush torso
		poseStack.pushPose();
		poseStack.scale(0.82f, 0.62f, 0.90f);
		resetPartPose(body, 0.0f, 0.0f, 0.0f);
		resetPartPose(jacket, 0.0f, 0.0f, 0.0f);
		body.render(poseStack, consumer, light, overlay);
		if (outerLayers) {
			jacket.render(poseStack, consumer, light, overlay);
		}
		poseStack.popPose();

		// 3. Cute stubby arms angled outward & slightly forward
		poseStack.pushPose();
		poseStack.translate(0.0f, 0.03f, 0.0f);
		poseStack.scale(0.75f, 0.54f, 0.75f);
		resetPartPose(rightArm, -0.25f, 0.0f, 0.42f);
		resetPartPose(rightSleeve, -0.25f, 0.0f, 0.42f);
		resetPartPose(leftArm, -0.25f, 0.0f, -0.42f);
		resetPartPose(leftSleeve, -0.25f, 0.0f, -0.42f);
		rightArm.render(poseStack, consumer, light, overlay);
		leftArm.render(poseStack, consumer, light, overlay);
		if (outerLayers) {
			rightSleeve.render(poseStack, consumer, light, overlay);
			leftSleeve.render(poseStack, consumer, light, overlay);
		}
		poseStack.popPose();

		// 4. Seated plush legs sticking forward and slightly splayed out
		poseStack.pushPose();
		poseStack.translate(0.0f, 0.02f, -0.04f);
		poseStack.scale(0.76f, 0.56f, 0.76f);
		float sitPitch = (float) Math.toRadians(-86.0);
		float splayYaw = (float) Math.toRadians(22.0);
		resetPartPose(rightLeg, sitPitch, splayYaw, 0.0f);
		resetPartPose(rightPants, sitPitch, splayYaw, 0.0f);
		resetPartPose(leftLeg, sitPitch, -splayYaw, 0.0f);
		resetPartPose(leftPants, sitPitch, -splayYaw, 0.0f);
		rightLeg.render(poseStack, consumer, light, overlay);
		leftLeg.render(poseStack, consumer, light, overlay);
		if (outerLayers) {
			rightPants.render(poseStack, consumer, light, overlay);
			leftPants.render(poseStack, consumer, light, overlay);
		}
		poseStack.popPose();

		poseStack.popPose();
	}

	private static void resetPartPose(ModelPart part, float xRot, float yRot, float zRot) {
		part.xRot = xRot;
		part.yRot = yRot;
		part.zRot = zRot;
	}
}
