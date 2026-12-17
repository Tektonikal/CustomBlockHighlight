package tektonikal.customblockhighlight.config;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
//? if >1.8.9 {
import net.minecraft.client.gui.components.toasts.SystemToast;
//?} else
//import org.polyfrost.oneconfig.api.notifications.v1.Notifications;
import net.minecraft.network.chat.Component;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import tektonikal.customblockhighlight.config.screenrenderbullshit.PresetsScreen;

import java.awt.Color;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class ConfigManager {
	private ConfigManager() {
	}

	private static final Logger LOGGER = LogManager.getLogger("CustomBlockHighlight");

	public static final Gson GSON = new GsonBuilder()
			.setFieldNamingPolicy(FieldNamingPolicy.IDENTITY)
			.serializeNulls()
			.registerTypeHierarchyAdapter(Color.class, new ColorTypeAdapter())
			.setPrettyPrinting()
			.create();

	private static final Path DEFAULT_PATH = FabricLoader.getInstance().getConfigDir().resolve("custom-block-highlight.json");

	private static Path path() {
		//? if >1.8.9
		if (!FabricLoader.getInstance().isModLoaded("oneconfigv1")) return DEFAULT_PATH;
		return CBHOneConfig.profileFolder().resolve("custom-block-highlight.json");
	}

	public static void save() {
		try {
			Files.writeString(path(), GSON.toJson(BlockHighlightConfig.ACTIVE_INSTANCE));
		} catch (IOException e) {
			LOGGER.error("Failed to save config", e);
		}
	}

	public static BlockHighlightConfig load() {
		Path path = path();
		if (Files.notExists(path) && Files.exists(DEFAULT_PATH)) return loadFromFile(DEFAULT_PATH);
		return loadFromFile(path);
	}

	public static BlockHighlightConfig copy(BlockHighlightConfig config) {
		return fromJson(GSON.toJsonTree(config).getAsJsonObject());
	}

	public static BlockHighlightConfig loadFromFile(Path path) {
		try {
			if (Files.notExists(path)) Files.writeString(path, GSON.toJson(new BlockHighlightConfig()));
			BlockHighlightConfig config = fromJson(GSON.fromJson(Files.readString(path), JsonObject.class));
			if (config != null) return config;
		} catch (IOException | RuntimeException e) {
			LOGGER.error("Failed to read config {}, using defaults", path, e);
		}
		return new BlockHighlightConfig();
	}

	public static boolean loadFromClipboard(String text) {
		BlockHighlightConfig config;
		try {
			config = fromJson(GSON.fromJson(text, JsonObject.class));
		} catch (RuntimeException e) {
			return false;
		}
		if (config == null) return false;
		BlockHighlightConfig.setActive(config);
		save();
		return true;
	}

	//? if >1.8.9
	private static final SystemToast.SystemToastId CLIPBOARD_TOAST = new SystemToast.SystemToastId();

	public static void loadFromClipboardWithNotice(String text) {
		boolean loaded = loadFromClipboard(text);
		Component title = Component.translatable("cbh.config.title");
		Component message = Component.translatable(loaded ? "cbh.config.load_from_clipboard.loaded" : "cbh.config.load_from_clipboard.failed");
		//? if >=26.2 {
		SystemToast.addOrUpdate(Minecraft.getInstance().gui.toastManager(), CLIPBOARD_TOAST, title, message);
		//?} elif >=1.21.2 {
		/*SystemToast.addOrUpdate(Minecraft.getInstance().getToastManager(), CLIPBOARD_TOAST, title, message);
		*///?} elif >1.8.9 {
		/*SystemToast.addOrUpdate(Minecraft.getInstance().getToasts(), CLIPBOARD_TOAST, title, message);
		*///?} else {
		/*
		// no toasts before 1.12. use oneconfig
		if (loaded) Notifications.success(title.getString(), message.getString());
		else Notifications.error(title.getString(), message.getString());
		*///?}
	}

	static BlockHighlightConfig fromJson(JsonObject json) {
		if (json == null) return null;
		BlockHighlightConfig config = GSON.fromJson(json, BlockHighlightConfig.class);
		if (!json.has("crystalHelperOnlyWhenHolding")) config.crystalHelperOnlyWhenHolding = false;
		if (!json.has("scaleOutSpeed")) config.scaleOutSpeed = config.scaleSpeed;
		if (!json.has("lineThicknessOutSpeed")) config.lineThicknessOutSpeed = config.lineThicknessAnimationSpeed;
		if (!json.has("lineCutOutSpeed")) config.lineCutOutSpeed = config.lineCutSpeed;
		if (!json.has("scaleOut")) config.scaleOut = config.scale;
		if (!json.has("lineThicknessOut")) config.lineThicknessOut = config.animateLineThickness;
		if (!json.has("lineCutOut")) config.lineCutOut = config.animateLineCuts;
		if (!json.has("layers")) migrateFixedLayers(json, config);
		return config.fixNulls();
	}

	private static void migrateFixedLayers(JsonObject json, BlockHighlightConfig config) {
		List<BlockHighlightConfig.LineConfig> layers = new ArrayList<>();
		for (String key : new String[]{"primary", "secondary", "tertiary"}) {
			if (!(json.get(key) instanceof JsonObject layer)) continue;
			BlockHighlightConfig.LineConfig lc = GSON.fromJson(layer, BlockHighlightConfig.LineConfig.class);
			if (layers.isEmpty() || lc.enabled) layers.add(lc);
		}
		if (layers.isEmpty()) return;
		config.outlineEnabled = layers.getFirst().enabled;
		layers.getFirst().enabled = true;
		config.layers = layers;
	}

	public static BlockHighlightConfig readBuiltInPreset(String name) {
		try (var stream = PresetsScreen.class.getResourceAsStream("/assets/customblockhighlight/presets/" + name + ".json")) {
			if (stream == null) throw new IOException("missing bundled preset " + name);
			BlockHighlightConfig config = fromJson(GSON.fromJson(new String(stream.readAllBytes(), StandardCharsets.UTF_8), JsonObject.class));
			if (config != null) return config;
		} catch (IOException | JsonParseException e) {
			LOGGER.error("Failed to read preset {}", name, e);
		}
		return new BlockHighlightConfig();
	}
}
