package tektonikal.customblockhighlight.mixin;

//? if >=26.3 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.SubmitRenderPhases;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import tektonikal.customblockhighlight.IrisCompat;
import tektonikal.customblockhighlight.Renderer;
import tektonikal.customblockhighlight.config.BlockHighlightConfig;

import java.util.List;

// move the targeted block's opaque cracks after the highlight, since vanilla draws them earlier in the solid pass
@Mixin(LevelRenderer.class)
public class BreakingOverlayMixin {
	// under oit, collect the crack here first so fabric's renderer api can still build custom block meshes
	@Unique
	private static final SubmitNodeStorage cbh$scratch = new SubmitNodeStorage();

	@WrapOperation(method = "submitBlockDestroyAnimation", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitBreakingBlockModel(Lcom/mojang/blaze3d/vertex/PoseStack;Ljava/util/List;IZ)V"))
	private void cbh$cracksOverHighlight(SubmitNodeCollector collector, PoseStack poseStack, List<BlockStateModelPart> parts, int progress, boolean translucent, Operation<Void> original, @Local(name = "pos") BlockPos pos) {
		if (translucent || !cbh$afterHighlight(pos)) {
			original.call(collector, poseStack, parts, progress, translucent);
			return;
		}
		if (!cbh$oit()) {
			// under classic transparency, translucent=true still uses DESTROY_TYPES and routes straight to breakingOverlay (after shapeOutlines)
			original.call(collector, poseStack, parts, progress, true);
			return;
		}
		original.call(cbh$scratch, poseStack, parts, progress, false);
		OrderedSubmitNodeCollector target = collector.order(Renderer.AFTER_CRACKS_ORDER + 1);
		FeatureRenderPhase.Output output = (submit, strictlyOrdered) -> target.submitCustom(SubmitRenderPhases.SOLID, submit);
		cbh$scratch.order(0).solid.sortInto(output);
	}

	@WrapOperation(method = "submitBlockEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderDispatcher;submit(Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
	private void cbh$blockEntityCracksOverHighlight(BlockEntityRenderDispatcher dispatcher, BlockEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, Operation<Void> original) {
		if (state.breakProgress == null || !cbh$afterHighlight(state.blockPos)) {
			original.call(dispatcher, state, poseStack, collector, camera);
			return;
		}
		if (cbh$oit()) {
			Renderer.oitCrumblingTarget = collector;
			try {
				original.call(dispatcher, state, poseStack, collector, camera);
			} finally {
				Renderer.oitCrumblingTarget = null;
			}
			return;
		}
		Renderer.classicCrumblingToOverlay = true;
		try {
			original.call(dispatcher, state, poseStack, collector, camera);
		} finally {
			Renderer.classicCrumblingToOverlay = false;
		}
	}

	@Unique
	private static boolean cbh$afterHighlight(BlockPos pos) {
		BlockHighlightConfig cfg = BlockHighlightConfig.getActiveInstance();
		Minecraft mc = Minecraft.getInstance();
		if (!cfg.enableModRendering || !cfg.fillEnabled && !cfg.outlineEnabled || cfg.fillOverCracks || mc.gui.hud.isHidden() && !cfg.showWhenNoHud) return false;
		if (cbh$oit() && IrisCompat.isShaderPackInUse()) return false;
		return mc.hitResult instanceof BlockHitResult hit && hit.getType() != HitResult.Type.MISS && hit.getBlockPos().equals(pos);
	}

	@Unique
	private static boolean cbh$oit() {
		return Minecraft.getInstance().gameRenderer.useImprovedTransparency();
	}
}
//?}
