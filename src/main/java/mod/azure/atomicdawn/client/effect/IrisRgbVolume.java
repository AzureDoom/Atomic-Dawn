package mod.azure.atomicdawn.client.effect;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL31;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.worldgen.ADBiomes;

public final class IrisRgbVolume {

    private record Uniforms(
        int sampler,
        int origin,
        int enabled,
        int fog
    ) {}

    private static final Map<Integer, Uniforms> PROGRAMS = new HashMap<>();

    private static final int CELLS = RgbLightVolume.SIZE * RgbLightVolume.SIZE * RgbLightVolume.SIZE;

    private static final ByteBuffer EMPTY = ByteBuffer.allocateDirect(4);

    private static ByteBuffer staging;

    private static volatile boolean invalidate;

    private static volatile boolean failed;

    private static int buffer;

    private static int texture;

    private static int unit = -1;

    private static boolean fullVolumeSupported;

    private static Object fogLevel;

    private static long fogTime;

    private static float fogBlend;

    private static RgbLightVolume.Volume uploaded;

    private IrisRgbVolume() {}

    public static boolean failed() {
        return failed || (buffer != 0 && !fullVolumeSupported);
    }

    public static void invalidatePrograms() {
        invalidate = true;
    }

    public static void onCurrentProgram() {
        if (IrisRgbShader.fogPatched() || (IrisRgbShader.patched() && !failed)) {
            onUse(GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM));
        }
    }

    public static void onUse(int program) {
        if (program == 0 || (!IrisRgbShader.fogPatched() && (!IrisRgbShader.patched() || failed))) {
            return;
        }
        Uniforms uniforms = null;
        try {
            if (invalidate) {
                PROGRAMS.clear();
                invalidate = false;
            }
            uniforms = PROGRAMS.computeIfAbsent(
                program,
                id -> new Uniforms(
                    GL20.glGetUniformLocation(id, "AD_IrisLightVolume"),
                    GL20.glGetUniformLocation(id, "AD_IrisLightOrigin"),
                    GL20.glGetUniformLocation(id, "AD_IrisLightEnabled"),
                    GL20.glGetUniformLocation(id, "AD_IrisCoastalFog")
                )
            );
            if (uniforms.fog() >= 0) {
                bindFog(uniforms.fog());
            }
            if (failed || uniforms.sampler() < 0 || uniforms.enabled() < 0) {
                return;
            }
            ensureTexture();
            var minecraft = Minecraft.getInstance();
            var volume = fullVolumeSupported && LightingBackend.irisRgb() && minecraft != null
                && minecraft.level != null && minecraft.gameRenderer != null ? RgbLightVolume.snapshot() : null;
            if (volume != uploaded) {
                upload(volume);
            }
            bindTexture();
            GL20.glUniform1i(uniforms.sampler(), unit);
            if (volume == null || uniforms.origin() < 0) {
                GL20.glUniform1i(uniforms.enabled(), 0);
                return;
            }
            var camera = minecraft.gameRenderer.mainCamera().position();
            GL20.glUniform3f(
                uniforms.origin(),
                (float) (volume.origin().getX() - camera.x),
                (float) (volume.origin().getY() - camera.y),
                (float) (volume.origin().getZ() - camera.z)
            );
            GL20.glUniform1i(uniforms.enabled(), 1);
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            if (uniforms != null && uniforms.enabled() >= 0) {
                try {
                    GL20.glUniform1i(uniforms.enabled(), 0);
                } catch (RuntimeException | LinkageError ignored) {}
            }
            AtomicDawn.LOGGER.warn("Atomic Dawn Iris RGB lighting disabled after an OpenGL error", e);
        }
    }

    private static void bindFog(int location) {
        GL20.glUniform1f(location, coastalFog());
    }

    public static float coastalFog() {
        var minecraft = Minecraft.getInstance();
        var active = minecraft != null && minecraft.level != null && minecraft.gameRenderer != null
            && ADWorldgenUtil.biomeIs(
                minecraft.level,
                BlockPos.containing(minecraft.gameRenderer.mainCamera().position()),
                ADBiomes.FAR_HARBOR_COAST
            );
        var level = minecraft == null ? null : minecraft.level;
        var now = System.nanoTime();
        if (level != fogLevel) {
            fogLevel = level;
            fogBlend = 0F;
            fogTime = now;
        }
        var elapsed = Math.min(0.1, Math.max(0.0, (now - fogTime) / 1_000_000_000.0));
        fogTime = now;
        var target = active ? 1F : 0F;
        fogBlend += (target - fogBlend) * (float) (1.0 - Math.exp(-elapsed * 2.5));
        if (Math.abs(target - fogBlend) < 0.001F) {
            fogBlend = target;
        }
        return fogBlend;
    }

    private static void ensureTexture() {
        if (buffer != 0) {
            return;
        }
        if (!GL.getCapabilities().OpenGL31) {
            throw new IllegalStateException("OpenGL 3.1 texture buffers are unavailable");
        }
        unit = GL11.glGetInteger(GL20.GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS) - 1;
        if (unit < 1) {
            throw new IllegalStateException("No texture unit available for Atomic Dawn RGB lighting");
        }
        fullVolumeSupported = GL11.glGetInteger(GL31.GL_MAX_TEXTURE_BUFFER_SIZE) >= CELLS;
        if (!fullVolumeSupported) {
            AtomicDawn.LOGGER.warn("Atomic Dawn Iris RGB lighting requires a texture buffer with {} texels", CELLS);
        }
        buffer = GL15.glGenBuffers();
        texture = GL11.glGenTextures();
        upload(null);
        bindTexture();
    }

    private static void upload(RgbLightVolume.Volume volume) {
        var previous = GL11.glGetInteger(GL31.GL_TEXTURE_BUFFER);
        GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, buffer);
        try {
            if (volume == null) {
                GL15.glBufferData(GL31.GL_TEXTURE_BUFFER, EMPTY, GL15.GL_DYNAMIC_DRAW);
            } else {
                if (staging == null) {
                    staging = ByteBuffer.allocateDirect(CELLS * 4);
                }
                staging.clear();
                staging.put(volume.cells()).flip();
                GL15.glBufferData(GL31.GL_TEXTURE_BUFFER, staging, GL15.GL_DYNAMIC_DRAW);
            }
            uploaded = volume;
        } finally {
            GL15.glBindBuffer(GL31.GL_TEXTURE_BUFFER, previous);
        }
    }

    private static void bindTexture() {
        var previous = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
        try {
            GL11.glBindTexture(GL31.GL_TEXTURE_BUFFER, texture);
            GL31.glTexBuffer(GL31.GL_TEXTURE_BUFFER, GL11.GL_RGBA8, buffer);
        } finally {
            GL13.glActiveTexture(previous);
        }
    }
}
