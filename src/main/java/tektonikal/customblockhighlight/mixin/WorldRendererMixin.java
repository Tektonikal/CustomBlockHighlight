package tektonikal.customblockhighlight.mixin;

//? if =1.8.9 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.platform.Lighting;
import net.minecraft.client.render.texture.TextureAtlas;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.Tesselator;
import net.minecraft.client.render.world.WorldRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tektonikal.customblockhighlight.config.BlockHighlightConfig;
import tektonikal.customblockhighlight.legacy.CeraShaders;

import java.util.ArrayList;
import java.util.List;

@Mixin(WorldRenderer.class)
public class WorldRendererMixin {
	@Unique
	private final List<Runnable> cbh$blockEntityCracks = new ArrayList<>();

	@Shadow
	private void setupMiningProgressState() {
	}

	@Shadow
	private void restoreMiningProgressState() {
	}

	@Inject(method = "renderBlockOutline", at = @At("HEAD"), cancellable = true)
	private void cbh$hideVanillaOutline(PlayerEntity camera, HitResult hit, int mode, float tickDelta, CallbackInfo ci) {
		if (BlockHighlightConfig.getActiveInstance().enableModRendering && !BlockHighlightConfig.getActiveInstance().drawVanillaOutline) ci.cancel();
	}

	// skip crack depth writes (matching modern) so cracks don't cut holes in the fill
	@Inject(method = "setupMiningProgressState", at = @At("TAIL"))
	private void cbh$skipCrackDepth(CallbackInfo ci) {
		if (BlockHighlightConfig.getActiveInstance().enableModRendering) GlStateManager.depthMask(false);
	}

	@WrapOperation(method = "renderEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/block/entity/BlockEntityRenderDispatcher;render(Lnet/minecraft/block/entity/BlockEntity;FI)V", ordinal = 2))
	private void cbh$deferBlockEntityCrack(BlockEntityRenderDispatcher dispatcher, BlockEntity entity, float tickDelta, int stage, Operation<Void> original) {
		BlockHighlightConfig cfg = BlockHighlightConfig.getActiveInstance();
		if (cfg.fillOverCracks || CeraShaders.active() || !cfg.enableModRendering || !cfg.fillEnabled && !cfg.outlineEnabled || Minecraft.getInstance().options.hideGui && !cfg.showWhenNoHud || !cbh$isHighlighted(entity)) {
			original.call(dispatcher, entity, tickDelta, stage);
		} else {
			cbh$blockEntityCracks.add(() -> original.call(dispatcher, entity, tickDelta, stage));
		}
	}

	@Unique
	private static boolean cbh$isHighlighted(BlockEntity entity) {
		HitResult hit = Minecraft.getInstance().crosshairTarget;
		if (hit == null || hit.type != HitResult.Type.BLOCK) return false;
		BlockPos target = hit.getPos();
		if (target.equals(entity.getPos())) return true;
		if (entity instanceof ChestBlockEntity chest) {
			return chest.eastNeighbor != null && target.equals(chest.eastNeighbor.getPos())
					|| chest.southNeighbor != null && target.equals(chest.southNeighbor.getPos());
		}
		return false;
	}

	@Inject(method = "renderMiningProgress", at = @At("TAIL"))
	private void cbh$renderBlockEntityCracks(Tesselator tesselator, BufferBuilder buffer, Entity camera, float tickDelta, CallbackInfo ci) {
		if (cbh$blockEntityCracks.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		Lighting.turnOn();
		mc.gameRenderer.enableLightMap();
		setupMiningProgressState();
		cbh$blockEntityCracks.forEach(Runnable::run);
		cbh$blockEntityCracks.clear();
		restoreMiningProgressState();
		mc.gameRenderer.disableLightMap();
		Lighting.turnOff();
		// GameRenderer calls BLOCKS_LOCATION.popFilter() right after renderMiningProgress, which acts on the bound texture
		mc.getTextureManager().bind(TextureAtlas.BLOCKS_LOCATION);
	}
}
*///?}
