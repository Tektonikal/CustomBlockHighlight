package tektonikal.customblockhighlight.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tektonikal.customblockhighlight.ArgentumMeshHooks;

import java.util.Collection;

@Pseudo
@Mixin(targets = "org.embeddedt.embeddium.impl.render.chunk.region.RenderRegionManager", remap = false)
public abstract class ArgentumMeshUploadMixin {
	@Inject(method = "uploadMeshes(Lorg/embeddedt/embeddium/impl/gl/device/CommandList;Ljava/util/Collection;Ljava/lang/Runnable;)V",
			at = @At("RETURN"), remap = false, require = 0)
	private void cbh$uploaded(@Coerce Object commands, Collection<?> results, Runnable callback, CallbackInfo ci) {
		ArgentumMeshHooks.uploaded(results);
	}
}
