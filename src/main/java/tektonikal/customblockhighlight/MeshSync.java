package tektonikal.customblockhighlight;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.*;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Tracks the non-air block snapshot associated with each uploaded Argentum section. */
public final class MeshSync {
	private MeshSync() {}

	private static final boolean ARGENTUM = FabricLoader.getInstance().isModLoaded("argentum");
	private static final short[] EMPTY = new short[256];
	private static final Map<Key, Section> SECTIONS = new HashMap<>();
	private static final Map<Object, short[]> OUTPUTS = Collections.synchronizedMap(new WeakHashMap<>());
	private static Object world;
	private static BlockHitResult last;
	private static boolean exact;
	private static boolean ready;
	private static volatile boolean disabled;

	private record Key(int x, int y, int z) {}

	private static final class Section {
		final Object owner;
		short[] rows = EMPTY;

		Section(Object owner) {
			this.owner = owner;
		}
	}

	private static void checkWorld() {
		Object current = Minecraft.getInstance().level;
		if (world != current) {
			world = current;
			SECTIONS.clear();
			OUTPUTS.clear();
			last = null;
			ready = false;
			exact = false;
		}
	}

	public static synchronized void register(Object owner, int x, int y, int z) {
		if (disabled) return;
		checkWorld();
		SECTIONS.put(new Key(x, y, z), new Section(owner));
	}

	public static synchronized void forget(Object owner, int x, int y, int z) {
		Key key = new Key(x, y, z);
		Section section = SECTIONS.get(key);
		if (section != null && section.owner == owner) SECTIONS.remove(key);
	}

	public static void capture(Object output, short[] rows) {
		if (!disabled && output != null) OUTPUTS.put(output, rows);
	}

	public static synchronized void uploaded(Object owner, int x, int y, int z, Object output, boolean empty) {
		if (disabled) return;
		checkWorld();
		short[] rows = OUTPUTS.remove(output);
		if (rows == null && !empty) return;
		Key key = new Key(x, y, z);
		Section section = SECTIONS.computeIfAbsent(key, ignored -> new Section(owner));
		if (section.owner != owner) return;
		section.rows = rows == null ? EMPTY : rows;
		if (rows != null) ready = true;
	}

	/** -1 means unknown, 0 absent from the snapshot, 1 present. */
	private static int occupancy(BlockPos pos) {
		if (!ready || disabled) return -1;
		int x = pos.getX(), y = pos.getY(), z = pos.getZ();
		Section section = SECTIONS.get(new Key(x >> 4, y >> 4, z >> 4));
		if (section == null) return -1;
		return (section.rows[((y & 15) << 4) | (z & 15)] >>> (x & 15)) & 1;
	}

	private static boolean adjacent(BlockPos a, BlockPos b) {
		return Math.abs(a.getX() - b.getX()) + Math.abs(a.getY() - b.getY()) + Math.abs(a.getZ() - b.getZ()) <= 2;
	}

	public static synchronized HitResult filter(HitResult hit) {
		exact = false;
		if (!ARGENTUM || disabled) return hit;
		checkWorld();
		Minecraft mc = Minecraft.getInstance();
		if (!ready || mc.level == null || !(hit instanceof BlockHitResult block)) {
			last = null;
			return hit;
		}
		BlockPos pos = block.getBlockPos();
		if (block.getType() != HitResult.Type.BLOCK || mc.level.isEmptyBlock(pos)) {
			last = null;
			return hit;
		}
		int occupied = occupancy(pos);
		if (occupied < 0) {
			last = null;
			return hit;
		}
		exact = true;
		if (occupied == 0) {
			if (last != null && adjacent(last.getBlockPos(), pos)
					&& !mc.level.isEmptyBlock(last.getBlockPos()) && occupancy(last.getBlockPos()) == 1) return last;
			last = null;
			return null;
		}
		last = block;
		return hit;
	}

	public static synchronized Direction connected(BlockPos pos, Direction direction) {
		return exact && direction != null && occupancy(pos.relative(direction)) == 0 ? null : direction;
	}

	public static boolean exact() {
		return exact && !disabled;
	}

	public static void finish() {
		exact = false;
	}

	public static synchronized void disable(Throwable error) {
		if (disabled) return;
		disabled = true;
		ready = exact = false;
		last = null;
		SECTIONS.clear();
		OUTPUTS.clear();
		System.getLogger("CustomBlockHighlight").log(System.Logger.Level.WARNING,
				"Argentum mesh synchronization disabled: incompatible renderer API", error);
	}
}
