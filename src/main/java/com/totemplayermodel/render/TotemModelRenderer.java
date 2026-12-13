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

	private ModelPart widePlayerRoot;
	private ModelPart slimPlayerRoot;

	private TotemModelRenderer() {}

	private ModelPart getRoot(boolean slim) {
		if (slim) {
			if (slimPlayerRoot == null) {
				slimPlayerRoot = LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, true), 64, 64).bakeRoot();
			}
			return slimPlayerRoot;
		}
		if (widePlayerRoot == null) {
			widePlayerRoot = LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot();
		}
		return widePlayerRoot;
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

		ModelPart root = getRoot(resolved.slim());
		var renderType = RenderTypes.entityTranslucent(resolved.skinTexture());
		if (resolved.style() == TotemStyle.PLUSHIE) {
			renderPlushie(root, poseStack, collector, renderType, light, overlay, TotemConfig.get().showOuterLayers);
		} else {
			renderStandingPlayer(root, poseStack, collector, renderType, light, overlay, TotemConfig.get().showOuterLayers);
		}
		poseStack.popPose();
	}

	@Override
	public void getExtents(Consumer<Vector3fc> output) {
		PoseStack poseStack = new PoseStack();
		poseStack.scale(0.44f, 0.44f, 0.44f);
		poseStack.scale(-1.0f, -1.0f, 1.0f);
		getRoot(false).getExtentsForGui(poseStack, output);
	}

	private static void applyDisplayTransform(PoseStack poseStack, ItemDisplayContext context, boolean leftHand, TotemStyle style, float userScale) {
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

	private static void renderStandingPlayer(ModelPart root, PoseStack poseStack, SubmitNodeCollector collector, net.minecraft.client.renderer.rendertype.RenderType renderType, int light, int overlay, boolean outerLayers) {
		poseStack.pushPose();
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
		if (outerLayers) {
			submitPart(collector, hat, poseStack, renderType, light, overlay);
			submitPart(collector, jacket, poseStack, renderType, light, overlay);
			submitPart(collector, rightSleeve, poseStack, renderType, light, overlay);
			submitPart(collector, leftSleeve, poseStack, renderType, light, overlay);
			submitPart(collector, rightPants, poseStack, renderType, light, overlay);
			submitPart(collector, leftPants, poseStack, renderType, light, overlay);
		}
		poseStack.popPose();
	}

	private static void renderPlushie(ModelPart root, PoseStack poseStack, SubmitNodeCollector collector, net.minecraft.client.renderer.rendertype.RenderType renderType, int light, int overlay, boolean outerLayers) {
		poseStack.pushPose();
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

		poseStack.pushPose();
		poseStack.scale(1.12f, 1.12f, 1.12f);
		resetPartPose(head, 0.04f, 0.0f, 0.0f);
		resetPartPose(hat, 0.04f, 0.0f, 0.0f);
		submitPart(collector, head, poseStack, renderType, light, overlay);
		if (outerLayers) submitPart(collector, hat, poseStack, renderType, light, overlay);
		poseStack.popPose();

		poseStack.pushPose();
		poseStack.scale(0.82f, 0.62f, 0.90f);
		resetPartPose(body, 0.0f, 0.0f, 0.0f);
		resetPartPose(jacket, 0.0f, 0.0f, 0.0f);
		submitPart(collector, body, poseStack, renderType, light, overlay);
		if (outerLayers) submitPart(collector, jacket, poseStack, renderType, light, overlay);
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
		if (outerLayers) {
			submitPart(collector, rightSleeve, poseStack, renderType, light, overlay);
			submitPart(collector, leftSleeve, poseStack, renderType, light, overlay);
		}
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
		if (outerLayers) {
			submitPart(collector, rightPants, poseStack, renderType, light, overlay);
			submitPart(collector, leftPants, poseStack, renderType, light, overlay);
		}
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
