package tektonikal.customblockhighlight.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tektonikal.customblockhighlight.ArgentumMeshHooks;

@Pseudo
@Mixin(targets = "org.embeddedt.embeddium.impl.render.chunk.RenderSection", remap = false)
public abstract class ArgentumSectionMixin {
	@Inject(method = "<init>(Lorg/embeddedt/embeddium/impl/render/chunk/region/RenderRegion;III)V", at = @At("RETURN"), remap = false, require = 0)
	private void cbh$register(CallbackInfo ci) {
		ArgentumMeshHooks.register(this);
	}

	@Inject(method = "delete()V", at = @At("RETURN"), remap = false, require = 0)
	private void cbh$forget(CallbackInfo ci) {
		ArgentumMeshHooks.forget(this);
	}
}
