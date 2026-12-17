package tektonikal.customblockhighlight.mixin;

//? if >=26.3 {
import com.llamalad7.mixinextras.injector.ModifyReceiver;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.phase.SimpleFeatureRenderPhase;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import tektonikal.customblockhighlight.Renderer;

// routes the targeted block entity's opaque crack after the highlight without switching to washed-out OIT destroy types
@Mixin(SubmitNodeCollection.class)
public class CrumblingOverlayMixin {
	@Shadow
	@Final
	public SimpleFeatureRenderPhase breakingOverlay;

	@ModifyReceiver(method = "submitCrumblingOverlay", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/phase/SimpleFeatureRenderPhase;submit(Lnet/minecraft/client/renderer/feature/submit/SubmitNode;)V"))
	private SimpleFeatureRenderPhase cbh$cracksOverHighlight(SimpleFeatureRenderPhase phase, SubmitNode submit, @Local(name = "translucent") boolean translucent) {
		if (translucent) return phase;
		if (Renderer.classicCrumblingToOverlay) return this.breakingOverlay;
		if (Renderer.oitCrumblingTarget != null && Renderer.oitCrumblingTarget.order(Renderer.AFTER_CRACKS_ORDER + 1) instanceof SubmitNodeCollection ordered) {
			return ordered.solid;
		}
		return phase;
	}
}
//?}
