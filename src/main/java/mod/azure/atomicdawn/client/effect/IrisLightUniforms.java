package mod.azure.atomicdawn.client.effect;

import net.minecraft.client.Minecraft;
import org.joml.Vector4f;

import mod.azure.atomicdawn.AtomicDawn;

public final class IrisLightUniforms {

    public static final int COUNT = 8;

    public static final String POSITION = "AD_DynLightPos";

    public static final String COLOR = "AD_DynLightColor";

    private static volatile boolean logged;

    private IrisLightUniforms() {}

    private static DynamicLights.Source source(int index) {
        if (!LightingBackend.canInstallIrisPack()) {
            return null;
        }
        var sources = DynamicLights.shaderSources();
        return index < sources.size() ? sources.get(index) : null;
    }

    public static Vector4f position(int index) {
        var source = source(index);
        var minecraft = Minecraft.getInstance();
        if (source == null || minecraft.gameRenderer == null) {
            return new Vector4f();
        }
        if (!logged) {
            logged = true;
            AtomicDawn.LOGGER.info("Atomic Dawn is sending dynamic lights to the shader pack");
        }
        var camera = minecraft.gameRenderer.mainCamera().position();
        return new Vector4f(
            (float) (source.pos().getX() + 0.5 - camera.x),
            (float) (source.pos().getY() + 0.5 - camera.y),
            (float) (source.pos().getZ() + 0.5 - camera.z),
            source.strength()
        );
    }

    public static Vector4f color(int index) {
        var source = source(index);
        if (source == null) {
            return new Vector4f();
        }
        int color = source.color();
        return new Vector4f(((color >>> 16) & 255) / 255F, ((color >>> 8) & 255) / 255F, (color & 255) / 255F, 1F);
    }

    static String glsl() {
        var builder = new StringBuilder();
        for (int i = 0; i < COUNT; i++) {
            builder.append("uniform vec4 ").append(POSITION).append(i).append(";\n");
            builder.append("uniform vec4 ").append(COLOR).append(i).append(";\n");
        }
        builder.append("""
            vec3 ad_dyn_light(vec3 position, vec4 light, vec4 color) {
                if (light.w <= 0.0) return vec3(0.0);
                float d = length(position - light.xyz);
                return max(light.w * color.rgb - vec3(d), vec3(0.0)) / 15.0;
            }

            vec3 ad_iris_rgb(vec3 position) {
                vec3 rgb = vec3(0.0);
            """);
        for (int i = 0; i < COUNT; i++) {
            builder.append("    rgb = max(rgb, ad_dyn_light(position, ")
                .append(POSITION)
                .append(i)
                .append(", ")
                .append(COLOR)
                .append(i)
                .append("));\n");
        }
        builder.append("    return rgb;\n}\n");
        return builder.toString();
    }
}
