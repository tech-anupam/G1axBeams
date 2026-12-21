package dev.g1ax.client;

import dev.g1ax.G1axbeams;
import dev.g1ax.StrikeType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.texture.GlTexture;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

public final class G1axPostRenderer {
	private static final Logger LOGGER = LoggerFactory.getLogger(G1axbeams.MOD_ID);
	private static final Identifier VERT_ID = G1axbeams.id("shaders/g1ax_post.vsh");
	private static final Identifier FRAG_ID = G1axbeams.id("shaders/g1ax_post.fsh");

	private static int program = 0;
	private static int vao = 0;
	private static int srcFbo = 0;
	private static int copyFbo = 0;
	private static int copyColorTex = 0;
	private static int copyDepthTex = 0;
	private static int cachedW = -1;
	private static int cachedH = -1;
	private static int cachedColorFmt = -1;
	private static int cachedDepthFmt = -1;
	private static int cachedSrcColorId = -1;
	private static int cachedSrcDepthId = -1;
	private static boolean failed = false;
	private static boolean loggedOnce = false;

	private static int uDiffuse = -1;
	private static int uDepth = -1;
	private static int uHasDepth = -1;
	private static int uInvProj = -1;
	private static int uInvView = -1;
	private static int uViewProj = -1;
	private static int uResolution = -1;
	private static int uAimCamOffset = -1;
	private static int uAimActive = -1;
	private static int uAimTime = -1;
	private static int uAimType = -1;
	private static int uAimHit = -1;
	private static int uAimLocked = -1;
	private static int uAimDanger = -1;
	private static int uStrikeCamOffset = -1;
	private static int uStrikeActive = -1;
	private static int uStrikeTime = -1;
	private static int uStrikeDuration = -1;
	private static int uStrikeImpact = -1;
	private static int uStrikeType = -1;
	private static int uStrikeRadius = -1;
	private static int uTempestOffsets = -1;
	private static int uFlash = -1;
	private static int uImpactFrame = -1;
	private static int uCinemaBars = -1;
	private static int uChroma = -1;
	private static int uGlobalTime = -1;
	private static int uStrikeVariant = -1;

	private static final FloatBuffer MAT_BUF = BufferUtils.createFloatBuffer(16);
	private static final IntBuffer VIEWPORT_BUF = BufferUtils.createIntBuffer(4);
	private static final ByteBuffer MASK_BUF = BufferUtils.createByteBuffer(4);
	private static final Matrix4f VIEW_MAT = new Matrix4f();
	private static final Matrix4f INV_PROJ = new Matrix4f();
	private static final Matrix4f INV_VIEW = new Matrix4f();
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
		ClientStrikeState.ClientStrike strike = ClientStrikeState.getPrimaryStrike(client.world.getRegistryKey());
		boolean aim = ClientStrikeState.isAiming();
		float flash = ClientStrikeState.getFlash();
		float impactFrame = ClientStrikeState.getImpactFrame();
		float cinemaBars = ClientStrikeState.getCinemaBars();
		float chroma = ClientStrikeState.getChroma();
		if (!aim && strike == null && flash <= 0.001f && impactFrame <= 0.001f && cinemaBars <= 0.001f && chroma <= 0.0001f) {
			return;
		}

		Framebuffer fb = client.getFramebuffer();
		if (!(fb.getColorAttachment() instanceof GlTexture colorTex) || !(fb.getDepthAttachment() instanceof GlTexture depthTex)) {
			return;
		}

		if (!ensureInitialized(client)) {
			return;
		}

		int w = fb.textureWidth;
		int h = fb.textureHeight;
		if (w <= 0 || h <= 0) {
			return;
		}

		int prevReadFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
		int prevDrawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
		int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
		int prevVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
		int prevActiveTex = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
		boolean prevDepthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
		boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
		boolean prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
		boolean prevScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
		boolean prevStencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
		boolean prevDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
		VIEWPORT_BUF.clear();
		GL11.glGetIntegerv(GL11.GL_VIEWPORT, VIEWPORT_BUF);
		MASK_BUF.clear();
		GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, MASK_BUF);

		GL13.glActiveTexture(GL13.GL_TEXTURE0);
		int prevTex0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
		int prevSampler0 = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
		GL13.glActiveTexture(GL13.GL_TEXTURE1);
		int prevTex1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
		int prevSampler1 = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);

		try {
			GL13.glActiveTexture(GL13.GL_TEXTURE0);
			GL33.glBindSampler(0, 0);
			int colorFmt = queryInternalFormat(colorTex.getGlId(), GL11.GL_RGBA8);
			int depthFmt = queryInternalFormat(depthTex.getGlId(), GL14.GL_DEPTH_COMPONENT32);

			int mainFbo = ensureSourceFbo(colorTex.getGlId(), depthTex.getGlId());
			ensureCopyTargets(w, h, colorFmt, depthFmt);

			GL11.glDisable(GL11.GL_SCISSOR_TEST);
			GL11.glDisable(GL11.GL_STENCIL_TEST);
			GL11.glDisable(GL11.GL_DEPTH_TEST);
			GL11.glDisable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glColorMask(true, true, true, true);
			GL11.glDepthMask(false);

			while (GL11.glGetError() != GL11.GL_NO_ERROR) {
			}

			GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, mainFbo);
			GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
			GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copyFbo);
			GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
			GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
			int colorErr = GL11.glGetError();

			GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
			int depthErr = GL11.glGetError();
			boolean hasDepth = depthErr == GL11.GL_NO_ERROR;

			if (!loggedOnce) {
				loggedOnce = true;
				int srcStatus = GL30.glCheckFramebufferStatus(GL30.GL_READ_FRAMEBUFFER);
				int dstStatus = GL30.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER);
				LOGGER.info("G1axBeams GL init: {}x{}, colorFmt=0x{}, depthFmt=0x{}, src=0x{}, dst=0x{}, colorErr=0x{}, depthErr=0x{}",
					w, h, Integer.toHexString(colorFmt), Integer.toHexString(depthFmt), Integer.toHexString(srcStatus),
					Integer.toHexString(dstStatus), Integer.toHexString(colorErr), Integer.toHexString(depthErr));
			}

			GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, mainFbo);
			GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
			GL11.glViewport(0, 0, w, h);

			GL20.glUseProgram(program);

			GL13.glActiveTexture(GL13.GL_TEXTURE0);
			GL33.glBindSampler(0, 0);
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, copyColorTex);
			GL20.glUniform1i(uDiffuse, 0);

			GL13.glActiveTexture(GL13.GL_TEXTURE1);
			GL33.glBindSampler(1, 0);
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, copyDepthTex);
			GL20.glUniform1i(uDepth, 1);
			GL20.glUniform1f(uHasDepth, hasDepth ? 1.0f : 0.0f);

			camera.getRotation().conjugate(CONJ_ROT);
			VIEW_MAT.identity().rotation(CONJ_ROT);
			INV_PROJ.set(projMatrix).invert();
			INV_VIEW.set(VIEW_MAT).invert();
			VIEW_PROJ.set(projMatrix).mul(VIEW_MAT);

			uploadMat(uInvProj, INV_PROJ);
			uploadMat(uInvView, INV_VIEW);
			uploadMat(uViewProj, VIEW_PROJ);

			GL20.glUniform2f(uResolution, (float) w, (float) h);
			Vec3d camPos = camera.getCameraPos();

			if (aim) {
				ClientStrikeState.updateAimRaycast(client, tickDelta);
			}
			BlockPos aimPos = ClientStrikeState.getAimBlock();
			GL20.glUniform3f(uAimCamOffset,
				(float) (camPos.x - (aimPos.getX() + 0.5)),
				(float) (camPos.y - (aimPos.getY() + 0.5)),
				(float) (camPos.z - (aimPos.getZ() + 0.5)));
			GL20.glUniform1f(uAimActive, aim ? 1.0f : 0.0f);
			GL20.glUniform1f(uAimTime, ClientStrikeState.getAimTime(tickDelta));
			GL20.glUniform1i(uAimType, ClientStrikeState.getAimType().id);
			GL20.glUniform1f(uAimHit, ClientStrikeState.isAimHit() ? 1.0f : 0.0f);
			GL20.glUniform1f(uAimLocked, ClientStrikeState.getAimEntityId() >= 0 ? 1.0f : 0.0f);
			GL20.glUniform1f(uAimDanger, ClientStrikeState.getAimDanger());

			if (strike != null) {
				GL20.glUniform3f(uStrikeCamOffset,
					(float) (camPos.x - (strike.origin.getX() + 0.5)),
					(float) (camPos.y - (strike.origin.getY() + 0.5)),
					(float) (camPos.z - (strike.origin.getZ() + 0.5)));
				GL20.glUniform1f(uStrikeActive, 1.0f);
				GL20.glUniform1f(uStrikeTime, (strike.ageTicks + tickDelta) / 20.0f);
				GL20.glUniform1f(uStrikeDuration, strike.type.durationTicks / 20.0f);
				GL20.glUniform1f(uStrikeImpact, strike.type.impactTick / 20.0f);
				GL20.glUniform1i(uStrikeType, strike.type.id);
				GL20.glUniform1f(uStrikeRadius, (float) strike.type.radius);
			} else {
				GL20.glUniform1f(uStrikeActive, 0.0f);
				GL20.glUniform1f(uStrikeTime, 0.0f);
				GL20.glUniform1f(uStrikeDuration, 1.0f);
				GL20.glUniform1f(uStrikeImpact, 1.0f);
				GL20.glUniform1i(uStrikeType, 0);
				GL20.glUniform1f(uStrikeRadius, 24.0f);
			}

			long seed = strike != null && strike.type == StrikeType.TEMPEST ? strike.seed : 42L;
			float[] offsets = new float[10];
			for (int i = 0; i < 5; i++) {
				offsets[i * 2] = ClientStrikeState.tempestOffsetX(seed, i);
				offsets[i * 2 + 1] = ClientStrikeState.tempestOffsetZ(seed, i);
			}
			GL20.glUniform2fv(uTempestOffsets, offsets);

			GL20.glUniform1f(uFlash, flash);
			GL20.glUniform1f(uImpactFrame, impactFrame);
			GL20.glUniform1f(uCinemaBars, cinemaBars);
			GL20.glUniform1f(uChroma, chroma);
			GL20.glUniform1f(uGlobalTime, ClientStrikeState.getGlobalTime(tickDelta));
			int variant = strike != null ? Math.floorMod((int) (strike.seed ^ (strike.seed >>> 32)), 3) : 0;
			GL20.glUniform1f(uStrikeVariant, (float) variant);

			GL30.glBindVertexArray(vao);
			GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
		} catch (Throwable t) {
			failed = true;
			LOGGER.error("G1axBeams shader pass failed", t);
		} finally {
			GL30.glBindVertexArray(prevVao);
			GL20.glUseProgram(prevProgram);
			GL13.glActiveTexture(GL13.GL_TEXTURE0);
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex0);
			GL33.glBindSampler(0, prevSampler0);
			GL13.glActiveTexture(GL13.GL_TEXTURE1);
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex1);
			GL33.glBindSampler(1, prevSampler1);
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

	private static void uploadMat(int location, Matrix4f mat) {
		MAT_BUF.clear();
		mat.get(MAT_BUF);
		GL20.glUniformMatrix4fv(location, false, MAT_BUF);
	}

	private static int queryInternalFormat(int texId, int fallback) {
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, texId);
		int fmt = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_INTERNAL_FORMAT);
		return fmt > 0 ? fmt : fallback;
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

	private static void ensureCopyTargets(int w, int h, int colorFmt, int depthFmt) {
		if (w == cachedW && h == cachedH && colorFmt == cachedColorFmt && depthFmt == cachedDepthFmt && copyFbo != 0) {
			return;
		}
		if (copyFbo != 0) GL30.glDeleteFramebuffers(copyFbo);
		if (copyColorTex != 0) GL11.glDeleteTextures(copyColorTex);
		if (copyDepthTex != 0) GL11.glDeleteTextures(copyDepthTex);

		copyColorTex = GL11.glGenTextures();
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, copyColorTex);
		GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, colorFmt, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);

		int depthUploadFormat = GL11.GL_DEPTH_COMPONENT;
		int depthUploadType = GL11.GL_UNSIGNED_INT;
		if (depthFmt == GL30.GL_DEPTH_COMPONENT32F) {
			depthUploadType = GL11.GL_FLOAT;
		} else if (depthFmt == GL30.GL_DEPTH24_STENCIL8) {
			depthUploadFormat = GL30.GL_DEPTH_STENCIL;
			depthUploadType = GL30.GL_UNSIGNED_INT_24_8;
		} else if (depthFmt == GL30.GL_DEPTH32F_STENCIL8) {
			depthUploadFormat = GL30.GL_DEPTH_STENCIL;
			depthUploadType = GL30.GL_FLOAT_32_UNSIGNED_INT_24_8_REV;
		}

		copyDepthTex = GL11.glGenTextures();
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, copyDepthTex);
		GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, depthFmt, w, h, 0, depthUploadFormat, depthUploadType, 0L);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, GL11.GL_NONE);

		copyFbo = GL30.glGenFramebuffers();
		GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, copyFbo);
		GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, copyColorTex, 0);
		int depthAttach = (depthFmt == GL30.GL_DEPTH24_STENCIL8 || depthFmt == GL30.GL_DEPTH32F_STENCIL8)
			? GL30.GL_DEPTH_STENCIL_ATTACHMENT
			: GL30.GL_DEPTH_ATTACHMENT;
		GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, depthAttach, GL11.GL_TEXTURE_2D, copyDepthTex, 0);

		cachedW = w;
		cachedH = h;
		cachedColorFmt = colorFmt;
		cachedDepthFmt = depthFmt;
	}

	private static boolean ensureInitialized(MinecraftClient client) {
		if (program != 0) {
			return true;
		}
		String vertSrc = readResource(client, VERT_ID);
		String fragSrc = readResource(client, FRAG_ID);
		if (vertSrc == null || fragSrc == null) {
			failed = true;
			LOGGER.error("Missing G1axBeams shader resources");
			return false;
		}
		int vs = compile(GL20.GL_VERTEX_SHADER, vertSrc);
		int fs = compile(GL20.GL_FRAGMENT_SHADER, fragSrc);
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
			LOGGER.error("G1axBeams shader link failed: {}", GL20.glGetProgramInfoLog(program));
			GL20.glDeleteProgram(program);
			program = 0;
			failed = true;
			return false;
		}
		vao = GL30.glGenVertexArrays();

		uDiffuse = GL20.glGetUniformLocation(program, "uDiffuse");
		uDepth = GL20.glGetUniformLocation(program, "uDepth");
		uHasDepth = GL20.glGetUniformLocation(program, "uHasDepth");
		uInvProj = GL20.glGetUniformLocation(program, "uInvProj");
		uInvView = GL20.glGetUniformLocation(program, "uInvView");
		uViewProj = GL20.glGetUniformLocation(program, "uViewProj");
		uResolution = GL20.glGetUniformLocation(program, "uResolution");
		uAimCamOffset = GL20.glGetUniformLocation(program, "uAimCamOffset");
		uAimActive = GL20.glGetUniformLocation(program, "uAimActive");
		uAimTime = GL20.glGetUniformLocation(program, "uAimTime");
		uAimType = GL20.glGetUniformLocation(program, "uAimType");
		uAimHit = GL20.glGetUniformLocation(program, "uAimHit");
		uAimLocked = GL20.glGetUniformLocation(program, "uAimLocked");
		uAimDanger = GL20.glGetUniformLocation(program, "uAimDanger");
		uStrikeCamOffset = GL20.glGetUniformLocation(program, "uStrikeCamOffset");
		uStrikeActive = GL20.glGetUniformLocation(program, "uStrikeActive");
		uStrikeTime = GL20.glGetUniformLocation(program, "uStrikeTime");
		uStrikeDuration = GL20.glGetUniformLocation(program, "uStrikeDuration");
		uStrikeImpact = GL20.glGetUniformLocation(program, "uStrikeImpact");
		uStrikeType = GL20.glGetUniformLocation(program, "uStrikeType");
		uStrikeRadius = GL20.glGetUniformLocation(program, "uStrikeRadius");
		uTempestOffsets = GL20.glGetUniformLocation(program, "uTempestOffsets");
		uFlash = GL20.glGetUniformLocation(program, "uFlash");
		uImpactFrame = GL20.glGetUniformLocation(program, "uImpactFrame");
		uCinemaBars = GL20.glGetUniformLocation(program, "uCinemaBars");
		uChroma = GL20.glGetUniformLocation(program, "uChroma");
		uGlobalTime = GL20.glGetUniformLocation(program, "uGlobalTime");
		uStrikeVariant = GL20.glGetUniformLocation(program, "uStrikeVariant");
		return true;
	}

	private static int compile(int type, String src) {
		int shader = GL20.glCreateShader(type);
		GL20.glShaderSource(shader, src);
		GL20.glCompileShader(shader);
		if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
			LOGGER.error("G1axBeams shader compile failed: {}", GL20.glGetShaderInfoLog(shader));
			GL20.glDeleteShader(shader);
			return 0;
		}
		return shader;
	}

	private static String readResource(MinecraftClient client, Identifier id) {
		Optional<Resource> res = client.getResourceManager().getResource(id);
		if (res.isEmpty()) {
			return null;
		}
		try (InputStream in = res.get().getInputStream()) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (Exception e) {
			LOGGER.error("Failed reading shader {}", id, e);
			return null;
		}
	}

	private G1axPostRenderer() {
	}
}
