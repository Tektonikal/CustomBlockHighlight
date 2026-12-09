package tektonikal.customblockhighlight.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import tektonikal.customblockhighlight.ArgentumMeshHooks;

@Pseudo
@Mixin(targets = "dev.rdh.argentum.impl.render.terrain.compile.task.ChunkBuilderMeshingTask", remap = false)
public abstract class ArgentumMeshTaskMixin {
	@Inject(method = "execute(Lorg/embeddedt/embeddium/impl/render/chunk/compile/ChunkBuildContext;Lorg/embeddedt/embeddium/impl/util/task/CancellationToken;)Lorg/embeddedt/embeddium/impl/render/chunk/compile/ChunkBuildOutput;",
			at = @At("RETURN"), remap = false, require = 0)
	private void cbh$capture(CallbackInfoReturnable<Object> cir) {
		ArgentumMeshHooks.capture(this, cir.getReturnValue());
	}
}
