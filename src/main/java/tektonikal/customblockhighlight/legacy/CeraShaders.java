package tektonikal.customblockhighlight.legacy;

//? if =1.8.9 {
/*import dev.rdh.cera.api.render.shaders.ShaderPack;
import net.fabricmc.loader.api.FabricLoader;

public final class CeraShaders {
	private static final boolean AVAILABLE = FabricLoader.getInstance().isModLoaded("cera") && hasApi();

	private CeraShaders() {
	}

	private static boolean hasApi() {
		try {
			Class.forName("dev.rdh.cera.api.render.shaders.ShaderPack", false, CeraShaders.class.getClassLoader());
			return true;
		} catch (ClassNotFoundException e) {
			return false;
		}
	}

	public static boolean active() {
		return AVAILABLE && ShaderPack.isActive();
	}

	public static void beginOutline() {
		if (AVAILABLE) ShaderPack.beginOutline();
	}

	public static void endOutline() {
		if (AVAILABLE) ShaderPack.endOutline();
	}
}
*///?}
