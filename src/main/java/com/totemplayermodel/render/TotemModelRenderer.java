package com.totemplayermodel.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.totemplayermodel.config.TotemConfig;
import com.totemplayermodel.config.TotemStyle;
import com.totemplayermodel.skin.TotemSkinResolver;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3fc;

public final class TotemModelRenderer implements SpecialModelRenderer<TotemSkinResolver.ResolvedTotem> {
	public static final TotemModelRenderer INSTANCE = new TotemModelRenderer();
	public static final Supplier<Vector3fc[]> EXTENTS = () -> {
		Set<Vector3fc> points = new HashSet<>();
		INSTANCE.getExtents(points::add);
		return points.toArray(new Vector3fc[0]);
	};

	private PlayerModel widePlayerModel;
	private PlayerModel slimPlayerModel;

	private TotemModelRenderer() {}

	private PlayerModel getModel(boolean slim) {
		if (slim) {
			if (slimPlayerModel == null) {
				slimPlayerModel = new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, true), 64, 64).bakeRoot(), true);
			}
			return slimPlayerModel;
		}
		if (widePlayerModel == null) {
			widePlayerModel = new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot(), false);
		}
		return widePlayerModel;
	}

	@Override
	public TotemSkinResolver.ResolvedTotem extractArgument(ItemStack stack) {
		return TotemSkinResolver.resolve(stack);
	}

	@Override
	public void submit(
		TotemSkinResolver.ResolvedTotem resolved,
		ItemDisplayContext displayContext,
		PoseStack poseStack,
		SubmitNodeCollector collector,
		int light,
		int overlay,
		boolean glint,
		int outlineColor
	) {
		poseStack.pushPose();
		applyDisplayTransform(poseStack, displayContext, displayContext.leftHand(), resolved.style(), TotemConfig.get().scale);
		poseStack.scale(-1.0f, -1.0f, 1.0f);

		PlayerModel model = getModel(resolved.slim());
		var renderType = RenderTypes.entityTranslucent(resolved.skinTexture());
		if (resolved.style() == TotemStyle.PLUSHIE) {
			renderPlushie(model, poseStack, collector, renderType, light, overlay, TotemConfig.get().showOuterLayers);
		} else {
			renderStandingPlayer(model, poseStack, collector, renderType, light, overlay, TotemConfig.get().showOuterLayers);
		}
		poseStack.popPose();
	}

	@Override
	public void getExtents(Consumer<Vector3fc> output) {
		PoseStack poseStack = new PoseStack();
		poseStack.scale(0.44f, 0.44f, 0.44f);
		poseStack.scale(-1.0f, -1.0f, 1.0f);
		getModel(false).root().getExtentsForGui(poseStack, output);
	}

	private static void applyDisplayTransform(PoseStack poseStack, ItemDisplayContext context, boolean leftHand, TotemStyle style, float userScale) {
		boolean plushie = style == TotemStyle.PLUSHIE;
		float handSign = leftHand ? -1.0f : 1.0f;
		switch (context) {
			case GUI -> {
				poseStack.translate(0.0f, plushie ? 0.10f : 0.16f, 0.0f);
				poseStack.mulPose(Axis.XP.rotationDegrees(12.0f));
				poseStack.mulPose(Axis.YP.rotationDegrees(155.0f));
				float s = (plushie ? 0.82f : 0.72f) * userScale;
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
				poseStack.translate(handSign * 0.03f, plushie ? 0.56f : 0.48f, 0.08f);
				poseStack.mulPose(Axis.ZP.rotationDegrees(90.0f));
				poseStack.mulPose(Axis.YP.rotationDegrees(180.0f + handSign * 12.0f));
				float s = (plushie ? 0.64f : 0.50f) * userScale;
				poseStack.scale(s, s, s);
			}
			case GROUND -> {
				poseStack.translate(0.0f, plushie ? 0.10f : 0.14f, 0.0f);
				poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
				float s = (plushie ? 0.46f : 0.34f) * userScale;
				poseStack.scale(s, s, s);
			}
			case FIXED -> {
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

	private static void renderStandingPlayer(PlayerModel model, PoseStack poseStack, SubmitNodeCollector collector, net.minecraft.client.renderer.rendertype.RenderType renderType, int light, int overlay, boolean outerLayers) {
		poseStack.pushPose();
		poseStack.translate(0.0f, -0.5f, 0.0f);
		ModelPart head = model.head;
		ModelPart hat = model.hat;
		ModelPart body = model.body;
		ModelPart jacket = model.jacket;
		ModelPart rightArm = model.rightArm;
		ModelPart rightSleeve = model.rightSleeve;
		ModelPart leftArm = model.leftArm;
		ModelPart leftSleeve = model.leftSleeve;
		ModelPart rightLeg = model.rightLeg;
		ModelPart rightPants = model.rightPants;
		ModelPart leftLeg = model.leftLeg;
		ModelPart leftPants = model.leftPants;
		hat.visible = outerLayers;
		jacket.visible = outerLayers;
		rightSleeve.visible = outerLayers;
		leftSleeve.visible = outerLayers;
		rightPants.visible = outerLayers;
		leftPants.visible = outerLayers;

		resetPartPose(head, 0.0f, 0.0f, 0.0f);
		resetPartPose(hat, 0.0f, 0.0f, 0.0f);
		resetPartPose(body, 0.0f, 0.0f, 0.0f);
		resetPartPose(jacket, 0.0f, 0.0f, 0.0f);
		resetPartPose(rightArm, 0.0f, 0.0f, 0.08f);
		resetPartPose(rightSleeve, 0.0f, 0.0f, 0.08f);
		resetPartPose(leftArm, 0.0f, 0.0f, -0.08f);
		resetPartPose(leftSleeve, 0.0f, 0.0f, -0.08f);
		resetPartPose(rightLeg, 0.0f, 0.0f, 0.0f);
		resetPartPose(rightPants, 0.0f, 0.0f, 0.0f);
		resetPartPose(leftLeg, 0.0f, 0.0f, 0.0f);
		resetPartPose(leftPants, 0.0f, 0.0f, 0.0f);

		submitPart(collector, head, poseStack, renderType, light, overlay);
		submitPart(collector, body, poseStack, renderType, light, overlay);
		submitPart(collector, rightArm, poseStack, renderType, light, overlay);
		submitPart(collector, leftArm, poseStack, renderType, light, overlay);
		submitPart(collector, rightLeg, poseStack, renderType, light, overlay);
		submitPart(collector, leftLeg, poseStack, renderType, light, overlay);
		poseStack.popPose();
	}

	private static void renderPlushie(PlayerModel model, PoseStack poseStack, SubmitNodeCollector collector, net.minecraft.client.renderer.rendertype.RenderType renderType, int light, int overlay, boolean outerLayers) {
		poseStack.pushPose();
		poseStack.translate(0.0f, -0.05f, 0.05f);
		ModelPart head = model.head;
		ModelPart hat = model.hat;
		ModelPart body = model.body;
		ModelPart jacket = model.jacket;
		ModelPart rightArm = model.rightArm;
		ModelPart rightSleeve = model.rightSleeve;
		ModelPart leftArm = model.leftArm;
		ModelPart leftSleeve = model.leftSleeve;
		ModelPart rightLeg = model.rightLeg;
		ModelPart rightPants = model.rightPants;
		ModelPart leftLeg = model.leftLeg;
		ModelPart leftPants = model.leftPants;
		hat.visible = outerLayers;
		jacket.visible = outerLayers;
		rightSleeve.visible = outerLayers;
		leftSleeve.visible = outerLayers;
		rightPants.visible = outerLayers;
		leftPants.visible = outerLayers;

		poseStack.pushPose();
		poseStack.scale(1.12f, 1.12f, 1.12f);
		resetPartPose(head, 0.04f, 0.0f, 0.0f);
		resetPartPose(hat, 0.04f, 0.0f, 0.0f);
		submitPart(collector, head, poseStack, renderType, light, overlay);
		poseStack.popPose();

		poseStack.pushPose();
		poseStack.scale(0.82f, 0.62f, 0.90f);
		resetPartPose(body, 0.0f, 0.0f, 0.0f);
		resetPartPose(jacket, 0.0f, 0.0f, 0.0f);
		submitPart(collector, body, poseStack, renderType, light, overlay);
		poseStack.popPose();

		poseStack.pushPose();
		poseStack.translate(0.0f, 0.03f, 0.0f);
		poseStack.scale(0.75f, 0.54f, 0.75f);
		resetPartPose(rightArm, -0.25f, 0.0f, 0.42f);
		resetPartPose(rightSleeve, -0.25f, 0.0f, 0.42f);
		resetPartPose(leftArm, -0.25f, 0.0f, -0.42f);
		resetPartPose(leftSleeve, -0.25f, 0.0f, -0.42f);
		submitPart(collector, rightArm, poseStack, renderType, light, overlay);
		submitPart(collector, leftArm, poseStack, renderType, light, overlay);
		poseStack.popPose();

		poseStack.pushPose();
		poseStack.translate(0.0f, 0.02f, -0.04f);
		poseStack.scale(0.76f, 0.56f, 0.76f);
		float sitPitch = (float) Math.toRadians(-86.0);
		float splayYaw = (float) Math.toRadians(22.0);
		resetPartPose(rightLeg, sitPitch, splayYaw, 0.0f);
		resetPartPose(rightPants, sitPitch, splayYaw, 0.0f);
		resetPartPose(leftLeg, sitPitch, -splayYaw, 0.0f);
		resetPartPose(leftPants, sitPitch, -splayYaw, 0.0f);
		submitPart(collector, rightLeg, poseStack, renderType, light, overlay);
		submitPart(collector, leftLeg, poseStack, renderType, light, overlay);
		poseStack.popPose();
		poseStack.popPose();
	}

	private static void submitPart(SubmitNodeCollector collector, ModelPart part, PoseStack poseStack, net.minecraft.client.renderer.rendertype.RenderType renderType, int light, int overlay) {
		collector.submitModelPart(part, poseStack, renderType, light, overlay, null);
	}

	private static void resetPartPose(ModelPart part, float xRot, float yRot, float zRot) {
		part.xRot = xRot;
		part.yRot = yRot;
		part.zRot = zRot;
	}
}
