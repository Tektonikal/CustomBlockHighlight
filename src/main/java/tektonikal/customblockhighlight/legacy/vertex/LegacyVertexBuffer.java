package tektonikal.customblockhighlight.legacy.vertex;

//? if =1.8.9 {
/*import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.platform.MemoryTracker;
import net.minecraft.util.math.BlockPos;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import tektonikal.customblockhighlight.RenderBackend;
import tektonikal.customblockhighlight.Renderer;
import tektonikal.customblockhighlight.legacy.phys.Vec3;
import tektonikal.customblockhighlight.util.BlendMode;
import tektonikal.customblockhighlight.util.DepthTestMode;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class LegacyVertexBuffer implements VertexConsumer {
	private static final int STRIDE = 8;
	private static final int X = 0, Y = 1, Z = 2, R = 3, G = 4, B = 5, A = 6, WIDTH = 7;
	private static final float CRACK_FACTOR = -3F, CRACK_UNITS = -16F;
	private static final float FACE_PROBE = 0.05F;
	private static final float VIEW_SHRINK = 1F - 1F / 256F;

	private static final int PACKED_STRIDE = 4;
	private static final boolean LITTLE_ENDIAN = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;

	private float[] data = new float[STRIDE * 256];
	private int vertices;
	private boolean lines;

	private final List<Batch> batches = new ArrayList<>();
	private int batchStart;
	private int[] packed = new int[0];
	private int[] uploaded = new int[0];
	private int uploadedLength = -1;
	private ByteBuffer uploadBuffer;
	private int vbo = -1;

	private record Batch(boolean lines, DepthTestMode mode, BlendMode blend, Boolean back, boolean cracked, int from, int to) {
	}

	@Override
	public VertexConsumer addVertex(float x, float y, float z) {
		int base = vertices * STRIDE;
		if (base + STRIDE > data.length) data = Arrays.copyOf(data, data.length * 2);
		data[base + X] = x;
		data[base + Y] = y;
		data[base + Z] = z;
		data[base + R] = 255;
		data[base + G] = 255;
		data[base + B] = 255;
		data[base + A] = 255;
		data[base + WIDTH] = 1F;
		vertices++;
		return this;
	}

	@Override
	public VertexConsumer setColor(int r, int g, int b, int a) {
		int base = (vertices - 1) * STRIDE;
		data[base + R] = r;
		data[base + G] = g;
		data[base + B] = b;
		data[base + A] = a;
		return this;
	}

	@Override
	public VertexConsumer setLineWidth(float width) {
		data[(vertices - 1) * STRIDE + WIDTH] = width;
		return this;
	}

	public void beginFrame() {
		batches.clear();
		vertices = 0;
	}

	public VertexConsumer beginBatch(boolean lines) {
		this.lines = lines;
		batchStart = vertices;
		return this;
	}

	public void endBatch(DepthTestMode mode, BlendMode blend) {
		if (vertices > batchStart) batches.add(new Batch(lines, mode, blend, null, false, batchStart, vertices));
	}

	public void endFillSide(DepthTestMode mode, BlendMode blend, boolean back) {
		boolean overCracks = !back && mode == DepthTestMode.NORMAL && Renderer.isBeingMined();
		int from = batchStart;
		boolean cracked = false;
		for (int quad = batchStart; quad < vertices; quad += 4) {
			boolean next = overCracks && cracked(quad);
			if (quad > from && next != cracked) {
				batches.add(new Batch(false, mode, blend, back, cracked, from, quad));
				from = quad;
			}
			cracked = next;
		}
		if (vertices > from) batches.add(new Batch(false, mode, blend, back, cracked, from, vertices));
	}

	private boolean cracked(int quad) {
		Vector3f corner = corner(quad), opposite = corner(quad + 2);
		Vector3f normal = corner(quad + 1).sub(corner).cross(new Vector3f(opposite).sub(corner));
		if (normal.lengthSquared() < 1.0E-12F) return false;
		normal.normalize(FACE_PROBE);
		Vector3f center = corner.add(opposite).mul(0.5F);
		Vec3 origin = Renderer.renderOrigin();
		for (int i = 0; i < 4; i++) {
			Vector3f outside = corner(quad + i).lerp(center, FACE_PROBE).add(normal);
			if (Renderer.isBlockEmpty(new BlockPos(origin.x + outside.x, origin.y + outside.y, origin.z + outside.z))) return true;
		}
		return false;
	}

	private Vector3f corner(int vertex) {
		int base = vertex * STRIDE;
		return new Vector3f(data[base + X], data[base + Y], data[base + Z]);
	}

	public void drawFrame(double x, double y, double z, boolean world) {
		if (batches.isEmpty()) {
			vertices = 0;
			return;
		}
		upload();
		GlStateManager.pushMatrix();
		GlStateManager.translated(x, y, z);
		GlStateManager.enableBlend();
		GlStateManager.blendFuncSeparate(770, 771, 1, 0);
		GlStateManager.disableTexture();
		GlStateManager.disableCull();
		GlStateManager.disableAlphaTest();
		GlStateManager.disableLighting();
		GlStateManager.shadeModel(GL11.GL_SMOOTH);
		GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);

		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
		GL11.glVertexPointer(3, GL11.GL_FLOAT, PACKED_STRIDE * 4, 0L);
		GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
		GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, PACKED_STRIDE * 4, 12L);
		GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
		for (Batch batch : batches) {
			applyBlend(batch.blend());
			GlStateManager.depthMask(batch.lines());
			applyDepth(batch.mode());
			if (batch.lines()) {
				pushViewShrink(batch.mode() == DepthTestMode.HIDDEN_ONLY ? VIEW_SHRINK * Renderer.HIDDEN_PULL : VIEW_SHRINK);
				drawLineRuns(batch.from(), batch.to());
				popViewShrink();
			} else {
				int count = batch.to() - batch.from();
				count -= count % 4;
				if (batch.back() != null) {
					float bias = batch.back() ? -RenderBackend.FILL_BIAS : RenderBackend.FILL_BIAS;
					// vanilla cracks write depth at -3, concealed front faces must beat them
					if (!batch.back() && batch.mode() == DepthTestMode.HIDDEN_ONLY) bias = -4F;
					float factor = batch.cracked() ? CRACK_FACTOR : bias, units = batch.cracked() ? CRACK_UNITS : bias;
					GlStateManager.enableCull();
					GlStateManager.enablePolygonOffset();
					GlStateManager.polygonOffset(factor, units);
					if (count > 0) GL11.glDrawArrays(GL11.GL_QUADS, batch.from(), count);
					GlStateManager.polygonOffset(0F, 0F);
					GlStateManager.disablePolygonOffset();
					GlStateManager.disableCull();
					continue;
				}
				boolean pull = world && batch.mode() != DepthTestMode.ALWAYS_PASS;
				if (pull) pushViewShrink(Renderer.HIDDEN_PULL);
				if (count > 0) GL11.glDrawArrays(GL11.GL_QUADS, batch.from(), count);
				if (pull) popViewShrink();
			}
		}
		GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
		GL11.glDisableClientState(GL11.GL_COLOR_ARRAY);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
		GlStateManager.clearColor();
		applyBlend(BlendMode.NORMAL);

		GL11.glLineWidth(1.0F);
		GlStateManager.depthMask(true);
		GlStateManager.enableDepthTest();
		GlStateManager.depthFunc(GL11.GL_LEQUAL);
		GlStateManager.shadeModel(GL11.GL_FLAT);
		GlStateManager.enableAlphaTest();
		GlStateManager.enableCull();
		GlStateManager.enableTexture();
		GlStateManager.disableBlend();
		GlStateManager.popMatrix();
		batches.clear();
		vertices = 0;
	}

	private void upload() {
		int length = vertices * PACKED_STRIDE;
		if (packed.length < length) packed = new int[Math.max(length, packed.length * 2)];
		for (int i = 0; i < vertices; i++) {
			int base = i * STRIDE;
			int out = i * PACKED_STRIDE;
			packed[out] = Float.floatToRawIntBits(data[base + X]);
			packed[out + 1] = Float.floatToRawIntBits(data[base + Y]);
			packed[out + 2] = Float.floatToRawIntBits(data[base + Z]);
			int r = (int) data[base + R] & 0xFF;
			int g = (int) data[base + G] & 0xFF;
			int b = (int) data[base + B] & 0xFF;
			int a = (int) data[base + A] & 0xFF;
			packed[out + 3] = LITTLE_ENDIAN ? a << 24 | b << 16 | g << 8 | r : r << 24 | g << 16 | b << 8 | a;
		}
		if (vbo != -1 && length == uploadedLength && Arrays.equals(packed, 0, length, uploaded, 0, length)) return;

		if (vbo == -1) vbo = GL15.glGenBuffers();
		if (uploadBuffer == null || uploadBuffer.capacity() < length * 4) {
			uploadBuffer = MemoryTracker.createByteBuffer(Math.max(length * 4, 4096));
		}
		IntBuffer ints = uploadBuffer.asIntBuffer();
		ints.put(packed, 0, length);
		uploadBuffer.position(0).limit(length * 4);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
		GL15.glBufferData(GL15.GL_ARRAY_BUFFER, uploadBuffer, GL15.GL_DYNAMIC_DRAW);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
		uploadBuffer.clear();

		if (uploaded.length < length) uploaded = new int[packed.length];
		System.arraycopy(packed, 0, uploaded, 0, length);
		uploadedLength = length;
	}

	private static void pushViewShrink(float shrink) {
		GL11.glMatrixMode(GL11.GL_PROJECTION);
		GL11.glPushMatrix();
		GL11.glScalef(shrink, shrink, shrink);
		GL11.glMatrixMode(GL11.GL_MODELVIEW);
	}

	private static void popViewShrink() {
		GL11.glMatrixMode(GL11.GL_PROJECTION);
		GL11.glPopMatrix();
		GL11.glMatrixMode(GL11.GL_MODELVIEW);
	}

	private void drawLineRuns(int from, int to) {
		int segments = (to - from) / 2;
		if (segments == 0) return;
		int start = 0;
		float width = widthAt(from);
		for (int i = 1; i <= segments; i++) {
			float next = i < segments ? widthAt(from + i * 2) : Float.NaN;
			if (next != width) {
				GL11.glLineWidth(Math.max(width, 0.01F));
				GL11.glDrawArrays(GL11.GL_LINES, from + start * 2, (i - start) * 2);
				start = i;
				width = next;
			}
		}
	}

	private float widthAt(int vertex) {
		int base = vertex * STRIDE;
		return (data[base + WIDTH] + data[base + STRIDE + WIDTH]) / 2F;
	}

	private static void applyBlend(BlendMode blend) {
		GlStateManager.blendFuncSeparate(blend.glSrc, blend.glDst, GL11.GL_ONE, GL11.GL_ZERO);
		GL14.glBlendEquation(blend.glEquation);
	}

	public static void applyDepth(DepthTestMode mode) {
		switch (mode) {
			case ALWAYS_PASS -> GlStateManager.disableDepthTest();
			case HIDDEN_ONLY -> {
				GlStateManager.enableDepthTest();
				GlStateManager.depthFunc(GL11.GL_GREATER);
			}
			case NORMAL -> {
				GlStateManager.enableDepthTest();
				GlStateManager.depthFunc(GL11.GL_LEQUAL);
			}
		}
	}
}
*///?}
