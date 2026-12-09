package tektonikal.customblockhighlight;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.Collection;

/** Optional integration: no compile-time or runtime dependency on Argentum is required. */
public final class ArgentumMeshHooks {
	private ArgentumMeshHooks() {}

	private static final MethodHandles.Lookup LOOKUP = MethodHandles.lookup();
	private static final String SUCCESS = "org.embeddedt.embeddium.impl.render.chunk.compile.executor.ChunkJobResult$Success";
	private static final String BUILD_OUTPUT = "org.embeddedt.embeddium.impl.render.chunk.compile.ChunkBuildOutput";
	private static volatile boolean failed;

	private record CaptureAccess(MethodHandle context, MethodHandle row) {}
	private record SectionAccess(MethodHandle x, MethodHandle y, MethodHandle z, MethodHandle disposed) {}
	private record ResultAccess(MethodHandle output, MethodHandle duration) {}

	private static MethodHandle method(Class<?> type, String name, Class<?> result, Class<?>... args) throws ReflectiveOperationException {
		Class<?>[] parameters = new Class<?>[args.length + 1];
		parameters[0] = Object.class;
		System.arraycopy(args, 0, parameters, 1, args.length);
		return LOOKUP.unreflect(type.getMethod(name, args)).asType(MethodType.methodType(result, parameters));
	}

	private static Field field(Class<?> type, String name) throws NoSuchFieldException {
		for (Class<?> current = type; current != null; current = current.getSuperclass()) {
			try {
				return current.getDeclaredField(name);
			} catch (NoSuchFieldException ignored) {
				// The target may inherit the field from its parent class.
			}
		}
		throw new NoSuchFieldException(name);
	}

	private static MethodHandle getter(Field field) throws IllegalAccessException {
		if (!field.trySetAccessible()) throw new IllegalAccessException(field.toString());
		return LOOKUP.unreflectGetter(field).asType(MethodType.methodType(Object.class, Object.class));
	}

	private static final ClassValue<CaptureAccess> CAPTURE = new ClassValue<>() {
		@Override protected CaptureAccess computeValue(Class<?> type) {
			try {
				Field context = field(type, "renderContext");
				return new CaptureAccess(getter(context), method(context.getType(), "originNonAirRow", int.class, int.class, int.class));
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
	};

	private static final ClassValue<SectionAccess> SECTION = new ClassValue<>() {
		@Override protected SectionAccess computeValue(Class<?> type) {
			try {
				return new SectionAccess(method(type, "getChunkX", int.class), method(type, "getChunkY", int.class),
						method(type, "getChunkZ", int.class), method(type, "isDisposed", boolean.class));
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
	};

	private static final ClassValue<ResultAccess> RESULT = new ClassValue<>() {
		@Override protected ResultAccess computeValue(Class<?> type) {
			try {
				return new ResultAccess(method(type, "output", Object.class), method(type, "executionTimeNanos", long.class));
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
	};

	private static final ClassValue<MethodHandle> RENDER = new ClassValue<>() {
		@Override protected MethodHandle computeValue(Class<?> type) {
			try {
				return getter(field(type, "render"));
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
	};

	private static boolean namedType(Object value, String name) {
		if (value == null) return false;
		for (Class<?> type = value.getClass(); type != null; type = type.getSuperclass()) {
			if (name.equals(type.getName())) return true;
		}
		return false;
	}

	private static void fail(Throwable error) {
		if (error instanceof VirtualMachineError fatal) throw fatal;
		if (error instanceof ThreadDeath fatal) throw fatal;
		failed = true;
		MeshSync.disable(error);
	}

	public static void capture(Object task, Object output) {
		if (failed || output == null) return;
		try {
			CaptureAccess access = CAPTURE.get(task.getClass());
			Object context = (Object) access.context.invokeExact(task);
			short[] rows = new short[256];
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) rows[(y << 4) | z] = (short) (int) access.row.invokeExact(context, y, z);
			}
			MeshSync.capture(output, rows);
		} catch (Throwable error) {
			fail(error);
		}
	}

	public static void register(Object section) {
		if (failed) return;
		try {
			SectionAccess access = SECTION.get(section.getClass());
			MeshSync.register(section, (int) access.x.invokeExact(section), (int) access.y.invokeExact(section), (int) access.z.invokeExact(section));
		} catch (Throwable error) {
			fail(error);
		}
	}

	public static void forget(Object section) {
		if (failed) return;
		try {
			SectionAccess access = SECTION.get(section.getClass());
			MeshSync.forget(section, (int) access.x.invokeExact(section), (int) access.y.invokeExact(section), (int) access.z.invokeExact(section));
		} catch (Throwable error) {
			fail(error);
		}
	}

	public static void uploaded(Collection<?> results) {
		if (failed) return;
		try {
			for (Object result : results) {
				if (!namedType(result, SUCCESS)) continue;
				ResultAccess access = RESULT.get(result.getClass());
				Object output = (Object) access.output.invokeExact(result);
				if (!namedType(output, BUILD_OUTPUT)) continue;
				Object section = (Object) RENDER.get(output.getClass()).invokeExact(output);
				SectionAccess coords = SECTION.get(section.getClass());
				if ((boolean) coords.disposed.invokeExact(section)) continue;
				boolean empty = (long) access.duration.invokeExact(result) == -1L;
				MeshSync.uploaded(section, (int) coords.x.invokeExact(section), (int) coords.y.invokeExact(section),
						(int) coords.z.invokeExact(section), output, empty);
			}
		} catch (Throwable error) {
			fail(error);
		}
	}
}
