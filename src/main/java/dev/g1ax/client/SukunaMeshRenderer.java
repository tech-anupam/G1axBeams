package dev.g1ax.client;

import dev.g1ax.G1axbeams;
import dev.g1ax.StrikeType;
import dev.g1ax.entity.SukunaBossEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.texture.GlTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.entity.Entity;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.DataInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.zip.GZIPInputStream;

public final class SukunaMeshRenderer {
	private static final Logger LOGGER = LoggerFactory.getLogger(G1axbeams.MOD_ID);
	private static final Identifier VERT_ID = G1axbeams.id("shaders/sukuna.vsh");
	private static final Identifier FRAG_ID = G1axbeams.id("shaders/sukuna.fsh");
	private static final Identifier MODEL_ID = G1axbeams.id("models/sukuna.bin");
	private static final Identifier TEX_ID = G1axbeams.id("textures/entity/sukuna.png");

	private static int program = 0;
	private static int vao = 0;
	private static int vbo = 0;
	private static int ebo = 0;
	private static int texId = 0;
	private static int indexCount = 0;
	private static int srcFbo = 0;
	private static int cachedSrcColorId = -1;
	private static int cachedSrcDepthId = -1;
	private static boolean failed = false;
	private static boolean loggedFirstDraw = false;

	private static int uViewProj = -1;
	private static int uWorldOffset = -1;
	private static int uScale = -1;
	private static int uYaw = -1;
	private static int uAnimTime = -1;
	private static int uStrikeTime = -1;
	private static int uPoseMode = -1;
	private static int uAlpha = -1;
	private static int uCamDir = -1;
	private static int uAlbedo = -1;

	private static final FloatBuffer MAT_BUF = BufferUtils.createFloatBuffer(16);
	private static final IntBuffer VIEWPORT_BUF = BufferUtils.createIntBuffer(4);
	private static final ByteBuffer MASK_BUF = BufferUtils.createByteBuffer(4);
	private static final Matrix4f VIEW_MAT = new Matrix4f();
	private static final Matrix4f VIEW_PROJ = new Matrix4f();
	private static final Quaternionf CONJ_ROT = new Quaternionf();

	public static void render(Camera camera, Matrix4f projMatrix, float tickDelta) {
		if (failed) {
			return;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || client.player == null) {
			return;
		}

		boolean aimShrine = ClientStrikeState.isAiming() && ClientStrikeState.getAimType() == StrikeType.SHRINE && ClientStrikeState.isAimHit();
		ClientStrikeState.ClientStrike strike = ClientStrikeState.getPrimaryStrike(client.world.getRegistryKey());
		boolean strikeShrine = strike != null && strike.type == StrikeType.SHRINE && strike.ageTicks < 196;

		List<SukunaBossEntity> bosses = new ArrayList<>();
		for (Entity e : client.world.getEntities()) {
			if (e instanceof SukunaBossEntity boss && boss.isAlive()) {
				bosses.add(boss);
			}
		}

		if (!aimShrine && !strikeShrine && bosses.isEmpty()) {
			return;
		}

		Framebuffer fb = client.getFramebuffer();
		if (!(fb.getColorAttachment() instanceof GlTexture colorTex) || !(fb.getDepthAttachment() instanceof GlTexture depthTex)) {
			return;
		}
		int w = fb.textureWidth;
		int h = fb.textureHeight;
		if (w <= 0 || h <= 0) {
			return;
		}

		if (!ensureInitialized(client)) {
			return;
		}

		int prevReadFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
		int prevDrawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
		int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
		int prevVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
		int prevActiveTex = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
		boolean prevDepthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
		boolean prevDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
		boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
		boolean prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
		boolean prevScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
		boolean prevStencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
		VIEWPORT_BUF.clear();
		GL11.glGetIntegerv(GL11.GL_VIEWPORT, VIEWPORT_BUF);
		MASK_BUF.clear();
		GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, MASK_BUF);
		GL13.glActiveTexture(GL13.GL_TEXTURE0);
		int prevTex0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
		int prevSampler0 = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);

		try {
			int mainFbo = ensureSourceFbo(colorTex.getGlId(), depthTex.getGlId());
			GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, mainFbo);
			GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
			GL11.glViewport(0, 0, w, h);
			GL11.glDisable(GL11.GL_SCISSOR_TEST);
			GL11.glDisable(GL11.GL_STENCIL_TEST);
			GL11.glColorMask(true, true, true, true);

			camera.getRotation().conjugate(CONJ_ROT);
			VIEW_MAT.identity().rotation(CONJ_ROT);
			VIEW_PROJ.set(projMatrix).mul(VIEW_MAT);

			Vec3d camPos = camera.getCameraPos();
			float animTime = ClientStrikeState.getGlobalTime(tickDelta);

			GL20.glUseProgram(program);
			uploadMat(uViewProj, VIEW_PROJ);
			GL13.glActiveTexture(GL13.GL_TEXTURE0);
			GL33.glBindSampler(0, 0);
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, texId);
			GL20.glUniform1i(uAlbedo, 0);
			GL20.glUniform1f(uAnimTime, animTime);

			GL11.glEnable(GL11.GL_DEPTH_TEST);
			GL11.glDepthFunc(GL11.GL_LEQUAL);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			GL30.glBindVertexArray(vao);

			while (GL11.glGetError() != GL11.GL_NO_ERROR) {
			}

			if (strikeShrine) {
				float age = strike.ageTicks + tickDelta;
				float st = age / 20.0f;
				float rise = Math.min(1.0f, age / 22.0f);
				float ease = 1.0f - (1.0f - rise) * (1.0f - rise) * (1.0f - rise);
				float spin = (1.0f - ease) * -0.75f;
				float fadeOut = age > 168.0f ? Math.max(0.0f, (196.0f - age) / 28.0f) : 1.0f;
				Vec3d pos = new Vec3d(strike.origin.getX() + 0.5, strike.origin.getY() + 1.0 - (1.0f - ease) * 16.0, strike.origin.getZ() + 14.5);
				GL20.glUniform1f(uStrikeTime, st);
				drawInstance(camPos, pos, 28.0f, spin, 2, fadeOut);
			}

			for (SukunaBossEntity boss : bosses) {
				double bx = MathHelper.lerp(tickDelta, boss.lastRenderX, boss.getX());
				double by = MathHelper.lerp(tickDelta, boss.lastRenderY, boss.getY());
				double bz = MathHelper.lerp(tickDelta, boss.lastRenderZ, boss.getZ());
				float yawDeg = MathHelper.lerpAngleDegrees(tickDelta, boss.lastBodyYaw, boss.bodyYaw);
				float yawRad = (float) Math.toRadians(-yawDeg);
				GL20.glUniform1f(uStrikeTime, 0.0f);
				drawInstance(camPos, new Vec3d(bx, by, bz), 4.2f, yawRad, 0, 1.0f);
			}

			if (aimShrine) {
				BlockPos aim = ClientStrikeState.getAimBlock();
				Vec3d pos = new Vec3d(aim.getX() + 0.5, aim.getY() + 1.0, aim.getZ() + 0.5);
				double dx = camPos.x - pos.x;
				double dz = camPos.z - pos.z;
				float yawRad = (float) Math.atan2(dx, dz);
				GL11.glDepthMask(false);
				GL20.glUniform1f(uStrikeTime, ClientStrikeState.getAimTime(tickDelta));
				drawInstance(camPos, pos, 18.0f, yawRad, 1, 0.88f);
			}

			if (!loggedFirstDraw) {
				loggedFirstDraw = true;
				int err = GL11.glGetError();
				int fboStat = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
				LOGGER.info("Sukuna first draw: aim={}, strike={}, bosses={}, fbo=0x{}, err=0x{}, idx={}",
					aimShrine, strikeShrine, bosses.size(), Integer.toHexString(fboStat), Integer.toHexString(err), indexCount);
			}
		} catch (Throwable t) {
			failed = true;
			LOGGER.error("Sukuna mesh render failed", t);
		} finally {
			GL30.glBindVertexArray(prevVao);
			GL20.glUseProgram(prevProgram);
			GL13.glActiveTexture(GL13.GL_TEXTURE0);
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex0);
			GL33.glBindSampler(0, prevSampler0);
			GL13.glActiveTexture(prevActiveTex);
			GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevReadFbo);
			GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDrawFbo);
			GL11.glViewport(VIEWPORT_BUF.get(0), VIEWPORT_BUF.get(1), VIEWPORT_BUF.get(2), VIEWPORT_BUF.get(3));
			GL11.glColorMask(MASK_BUF.get(0) != 0, MASK_BUF.get(1) != 0, MASK_BUF.get(2) != 0, MASK_BUF.get(3) != 0);
			GL11.glDepthMask(prevDepthMask);
			if (prevDepthTest) GL11.glEnable(GL11.GL_DEPTH_TEST); else GL11.glDisable(GL11.GL_DEPTH_TEST);
			if (prevBlend) GL11.glEnable(GL11.GL_BLEND); else GL11.glDisable(GL11.GL_BLEND);
			if (prevCull) GL11.glEnable(GL11.GL_CULL_FACE); else GL11.glDisable(GL11.GL_CULL_FACE);
			if (prevScissor) GL11.glEnable(GL11.GL_SCISSOR_TEST); else GL11.glDisable(GL11.GL_SCISSOR_TEST);
			if (prevStencil) GL11.glEnable(GL11.GL_STENCIL_TEST); else GL11.glDisable(GL11.GL_STENCIL_TEST);
		}
	}

	private static int ensureSourceFbo(int colorId, int depthId) {
		if (srcFbo == 0) {
			srcFbo = GL30.glGenFramebuffers();
		}
		if (colorId != cachedSrcColorId || depthId != cachedSrcDepthId) {
			GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, srcFbo);
			GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, colorId, 0);
			GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, depthId, 0);
			cachedSrcColorId = colorId;
			cachedSrcDepthId = depthId;
		}
		return srcFbo;
	}

	private static void drawInstance(Vec3d camPos, Vec3d worldPos, float scale, float yawRad, int poseMode, float alpha) {
		float ox = (float) (worldPos.x - camPos.x);
		float oy = (float) (worldPos.y - camPos.y);
		float oz = (float) (worldPos.z - camPos.z);
		GL11.glDepthMask(poseMode != 1);
		GL20.glUniform3f(uWorldOffset, ox, oy, oz);
		GL20.glUniform1f(uScale, scale);
		GL20.glUniform1f(uYaw, yawRad);
		GL20.glUniform1i(uPoseMode, poseMode);
		GL20.glUniform1f(uAlpha, alpha);
		GL20.glUniform3f(uCamDir, -ox, -oy + scale * 0.55f, -oz);
		GL11.glDrawElements(GL11.GL_TRIANGLES, indexCount, GL11.GL_UNSIGNED_INT, 0L);
	}

	private static boolean ensureInitialized(MinecraftClient client) {
		if (program != 0 && vao != 0 && texId != 0) {
			return true;
		}
		String vsSrc = readText(client, VERT_ID);
		String fsSrc = readText(client, FRAG_ID);
		if (vsSrc == null || fsSrc == null) {
			failed = true;
			LOGGER.error("Missing Sukuna shader files");
			return false;
		}
		int vs = compile(GL20.GL_VERTEX_SHADER, vsSrc);
		int fs = compile(GL20.GL_FRAGMENT_SHADER, fsSrc);
		if (vs == 0 || fs == 0) {
			failed = true;
			return false;
		}
		program = GL20.glCreateProgram();
		GL20.glAttachShader(program, vs);
		GL20.glAttachShader(program, fs);
		GL20.glLinkProgram(program);
		GL20.glDeleteShader(vs);
		GL20.glDeleteShader(fs);
		if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
			LOGGER.error("Sukuna shader link failed: {}", GL20.glGetProgramInfoLog(program));
			failed = true;
			return false;
		}

		uViewProj = GL20.glGetUniformLocation(program, "uViewProj");
		uWorldOffset = GL20.glGetUniformLocation(program, "uWorldOffset");
		uScale = GL20.glGetUniformLocation(program, "uScale");
		uYaw = GL20.glGetUniformLocation(program, "uYaw");
		uAnimTime = GL20.glGetUniformLocation(program, "uAnimTime");
		uStrikeTime = GL20.glGetUniformLocation(program, "uStrikeTime");
		uPoseMode = GL20.glGetUniformLocation(program, "uPoseMode");
		uAlpha = GL20.glGetUniformLocation(program, "uAlpha");
		uCamDir = GL20.glGetUniformLocation(program, "uCamDir");
		uAlbedo = GL20.glGetUniformLocation(program, "uAlbedo");

		if (!loadMesh(client) || !loadTexture(client)) {
			failed = true;
			return false;
		}
		return true;
	}

	private static boolean loadMesh(MinecraftClient client) {
		Optional<Resource> res = client.getResourceManager().getResource(MODEL_ID);
		if (res.isEmpty()) {
			LOGGER.error("Missing Sukuna model {}", MODEL_ID);
			return false;
		}
		try (DataInputStream in = new DataInputStream(new GZIPInputStream(res.get().getInputStream()))) {
			int nv = in.readInt();
			int nt = in.readInt();
			FloatBuffer vbuf = BufferUtils.createFloatBuffer(nv * 8);
			for (int i = 0; i < nv * 8; i++) {
				vbuf.put(in.readFloat());
			}
			vbuf.flip();
			indexCount = nt * 3;
			IntBuffer ibuf = BufferUtils.createIntBuffer(indexCount);
			for (int i = 0; i < indexCount; i++) {
				ibuf.put(in.readInt());
			}
			ibuf.flip();

			vao = GL30.glGenVertexArrays();
			GL30.glBindVertexArray(vao);
			vbo = GL15.glGenBuffers();
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
			GL15.glBufferData(GL15.GL_ARRAY_BUFFER, vbuf, GL15.GL_STATIC_DRAW);

			ebo = GL15.glGenBuffers();
			GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, ebo);
			GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, ibuf, GL15.GL_STATIC_DRAW);

			int stride = 8 * 4;
			GL20.glEnableVertexAttribArray(0);
			GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, stride, 0L);
			GL20.glEnableVertexAttribArray(1);
			GL20.glVertexAttribPointer(1, 3, GL11.GL_FLOAT, false, stride, 12L);
			GL20.glEnableVertexAttribArray(2);
			GL20.glVertexAttribPointer(2, 2, GL11.GL_FLOAT, false, stride, 24L);
			GL30.glBindVertexArray(0);
			LOGGER.info("Loaded Sukuna mesh: {} verts, {} tris", nv, nt);
			return true;
		} catch (Throwable t) {
			LOGGER.error("Failed loading Sukuna mesh", t);
			return false;
		}
	}

	private static boolean loadTexture(MinecraftClient client) {
		Optional<Resource> res = client.getResourceManager().getResource(TEX_ID);
		if (res.isEmpty()) {
			LOGGER.error("Missing Sukuna texture {}", TEX_ID);
			return false;
		}
		try (InputStream in = res.get().getInputStream(); NativeImage img = NativeImage.read(in)) {
			int w = img.getWidth();
			int h = img.getHeight();
			ByteBuffer buf = BufferUtils.createByteBuffer(w * h * 4);
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					int argb = img.getColorArgb(x, y);
					buf.put((byte) ((argb >> 16) & 0xFF));
					buf.put((byte) ((argb >> 8) & 0xFF));
					buf.put((byte) (argb & 0xFF));
					buf.put((byte) ((argb >> 24) & 0xFF));
				}
			}
			buf.flip();
			texId = GL11.glGenTextures();
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, texId);
			GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
			LOGGER.info("Loaded Sukuna texture: {}x{}", w, h);
			return true;
		} catch (Throwable t) {
			LOGGER.error("Failed loading Sukuna texture", t);
			return false;
		}
	}

	private static void uploadMat(int location, Matrix4f mat) {
		MAT_BUF.clear();
		mat.get(MAT_BUF);
		GL20.glUniformMatrix4fv(location, false, MAT_BUF);
	}

	private static int compile(int type, String src) {
		int s = GL20.glCreateShader(type);
		GL20.glShaderSource(s, src);
		GL20.glCompileShader(s);
		if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
			LOGGER.error("Sukuna shader compile failed: {}", GL20.glGetShaderInfoLog(s));
			GL20.glDeleteShader(s);
			return 0;
		}
		return s;
	}

	private static String readText(MinecraftClient client, Identifier id) {
		Optional<Resource> res = client.getResourceManager().getResource(id);
		if (res.isEmpty()) {
			return null;
		}
		try (InputStream in = res.get().getInputStream()) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (Throwable t) {
			return null;
		}
	}

	private SukunaMeshRenderer() {
	}
}
