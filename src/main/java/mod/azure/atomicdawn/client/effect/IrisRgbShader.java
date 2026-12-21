package mod.azure.atomicdawn.client.effect;

import java.util.regex.Pattern;

import mod.azure.atomicdawn.AtomicDawn;

public final class IrisRgbShader {

    private static final Pattern VERSION = Pattern.compile("(?m)^\\s*#version\\s+(\\d+)");

    private static final Pattern MAIN = Pattern.compile("\\bvoid\\s+main\\s*\\(\\s*(?:void\\s*)?\\)\\s*\\{");

    private static final Pattern INIT = Pattern.compile("\\b_vert_init\\s*\\(\\s*\\)\\s*;");

    private static final Pattern DEPTH_MAIN = Pattern.compile("\\bvoid\\s+iris_depthMain\\s*\\(\\s*\\)\\s*\\{");

    private static final Pattern COLOR_READ = Pattern.compile("(=\\s*)_vert_color\\b");

    private static final Pattern COMPLEMENTARY_LIGHTING = Pattern.compile(
        "\\bvoid\\s+DoLighting\\s*\\([^)]*\\bvec3\\s+playerPos\\b[^)]*\\)\\s*\\{"
    );

    private static final Pattern COMPLEMENTARY_BLOCKLIGHT = Pattern.compile(
        "\\bvec3\\s+blockLighting\\s*=\\s*lightmapXM\\s*\\*\\s*blocklightCol\\s*;"
    );

    private static final String COMPLEMENTARY_MARKER = "GetLightMapCoordinates";

    private static final Pattern FOG = Pattern.compile(
        "\\bvoid\\s+DoFog\\s*\\(\\s*inout\\s+vec4\\s+color\\s*,[^)]*\\bfloat\\s+lViewPos\\b[^)]*\\bbool\\s+isReflection\\b[^)]*\\)\\s*\\{"
    );

    private static volatile boolean fogPatched;

    private static final String GLSL = """
        uniform samplerBuffer AD_IrisLightVolume;
        uniform vec3 AD_IrisLightOrigin;
        uniform int AD_IrisLightEnabled;

        vec3 ad_iris_cell(ivec3 p) {
            if (any(lessThan(p, ivec3(0))) || any(greaterThanEqual(p, ivec3(64)))) return vec3(0.0);
            return texelFetch(AD_IrisLightVolume, p.x + 64 * (p.z + 64 * p.y)).rgb;
        }

        vec3 ad_iris_rgb(vec3 position) {
            if (AD_IrisLightEnabled == 0) return vec3(0.0);
            vec3 p = position - AD_IrisLightOrigin - vec3(0.5);
            ivec3 base = ivec3(floor(p));
            vec3 f = fract(p);
            vec3 rgb = vec3(0.0);
            for (int i = 0; i < 8; i++) {
                ivec3 offset = ivec3(i & 1, (i >> 1) & 1, (i >> 2) & 1);
                vec3 w = mix(vec3(1.0) - f, f, vec3(offset));
                rgb += ad_iris_cell(base + offset) * w.x * w.y * w.z;
            }
            return rgb;
        }

        vec3 ad_iris_tint(vec3 position, vec2 lightCoord) {
            vec3 rgb = ad_iris_rgb(position);
            float peak = max(rgb.r, max(rgb.g, rgb.b));
            if (peak <= 0.0001) return vec3(1.0);
            float skyLight = clamp(lightCoord.y / 240.0, 0.0, 1.0);
            float weight = clamp(peak * 2.0, 0.0, 1.0) / (1.0 + skyLight);
            return mix(vec3(1.0), rgb / peak, weight);
        }
        """;

    private static volatile boolean patched;

    private static volatile boolean packLogged;

    private static volatile boolean packAdapted;

    private static final String UNIFORM_MARKER = IrisLightUniforms.POSITION + "0";

    private static final String UNIFORM_GLSL = IrisLightUniforms.glsl();

    private IrisRgbShader() {}

    public static boolean patched() {
        return patched;
    }

    public static boolean fogPatched() {
        return fogPatched;
    }

    public static String patch(String source) {
        if (source == null) {
            return null;
        }
        source = patchFog(source);
        if (LightingBackend.canInstallIris() && !source.contains(UNIFORM_MARKER)) {
            source = patchPhoton(source, GLSL);
            source = patchComplementary(source, GLSL);
        }
        if (
            !LightingBackend.canInstallIris() || packAdapted || source.contains("AD_IrisLightVolume")
                || source.contains("COLOREDLIGHT_") || source.contains(COMPLEMENTARY_MARKER)
                || !source.contains("_vert_color")
                || !source.contains("_vert_tex_light_coord")
        ) {
            return source;
        }
        var main = MAIN.matcher(source);
        var version = VERSION.matcher(source);
        if (!main.find() || !version.find() || Integer.parseInt(version.group(1)) < 140) {
            return source;
        }
        var depthMain = DEPTH_MAIN.matcher(source);
        int entry = depthMain.find() ? depthMain.start() : main.start();
        int body = entry == main.start() ? main.end() : depthMain.end();
        if (source.contains("shadowModelView * position") || source.contains("shadowProjection * shadowModelView")) {
            return source;
        }
        var init = INIT.matcher(source);
        var position = source.contains("getVertexPosition()")
            ? "getVertexPosition().xyz"
            : source.contains("iris_RegionOffset") && source.contains("_get_draw_translation")
                && source.contains("u_CameraOffset")
                    ? "(_vert_position + iris_RegionOffset + _get_draw_translation(_draw_id)) - u_CameraOffset"
                    : null;
        if (position == null) {
            return source;
        }
        var output = new StringBuilder(source);
        var tint = "ad_iris_tint(" + position + ", _vert_tex_light_coord)";
        if (init.find(body)) {
            output.insert(init.end(), "\n    _vert_color.rgb *= " + tint + ";\n");
        } else {
            var read = COLOR_READ.matcher(source);
            if (!read.find(body)) {
                return source;
            }
            output.replace(
                read.end() - "_vert_color".length(),
                read.end(),
                "(_vert_color * vec4(" + tint + ", 1.0))"
            );
        }
        output.insert(entry, GLSL + "\n");
        IrisRgbVolume.invalidatePrograms();
        patched = true;
        return output.toString();
    }

    public static String patchPack(String source) {
        if (source == null) {
            return null;
        }
        source = patchFog(source);
        if (LightingBackend.canInstallIrisPack()) {
            var patchedSource = patchComplementary(patchPhoton(source, UNIFORM_GLSL), UNIFORM_GLSL);
            if (patchedSource.equals(source) && !source.contains(UNIFORM_MARKER)) {
                patchedSource = IrisPackLightAdapter.patch(source, UNIFORM_GLSL);
            }
            if (!patchedSource.equals(source)) {
                packAdapted = true;
            }
            if (!patchedSource.equals(source) && !packLogged) {
                packLogged = true;
                AtomicDawn.LOGGER.info("Atomic Dawn added dynamic light colour to the shader pack lighting");
            }
            source = patchedSource;
        }
        return source;
    }

    private static String patchComplementary(String source, String helper) {
        if (source.contains("AD_IrisLightVolume") || source.contains(UNIFORM_MARKER)) {
            return source;
        }
        var lighting = COMPLEMENTARY_LIGHTING.matcher(source);
        if (!lighting.find()) {
            return source;
        }
        int end = functionEnd(source, lighting.end());
        var blockLight = COMPLEMENTARY_BLOCKLIGHT.matcher(source);
        if (end < 0 || !blockLight.find(lighting.end()) || blockLight.start() >= end) {
            return source;
        }
        var output = new StringBuilder(source);
        output.insert(
            blockLight.end(),
            """

                    vec3 adComplementaryRgb = ad_iris_rgb(playerPos);
                    float adComplementaryPeak = max(adComplementaryRgb.r, max(adComplementaryRgb.g, adComplementaryRgb.b));
                    if (adComplementaryPeak > 0.0001) {
                        const vec3 adLuma = vec3(0.2126, 0.7152, 0.0722);
                        vec3 adHue = adComplementaryRgb / adComplementaryPeak;
                        vec3 adColor = adHue * dot(blocklightCol, adLuma) / max(dot(adHue, adLuma), 0.05);
                        blockLighting = mix(blockLighting, lightmapXM * adColor, clamp(adComplementaryPeak * 2.0, 0.0, 1.0));
                    }
                """
        );
        return applied(output, lighting.start(), helper);
    }

    private static String applied(StringBuilder output, int at, String helper) {
        output.insert(at, helper + "\n");
        if (GLSL.equals(helper)) {
            IrisRgbVolume.invalidatePrograms();
            patched = true;
        }
        return output.toString();
    }

    private static String patchPhoton(String source, String helper) {
        if (
            source.contains("AD_IrisLightVolume") || source.contains(UNIFORM_MARKER)
                || !source.contains("get_blocklight_falloff")
                || !source.contains("blocklight_scale") || !source.contains("material.emission * emission_scale")
        ) {
            return source;
        }
        var match = Pattern.compile(
            "\\bvec3\\s+get_diffuse_lighting\\s*\\(\\s*Material\\s+material\\s*,\\s*vec3\\s+scene_pos\\b[^)]*\\)\\s*\\{"
        ).matcher(source);
        if (!match.find()) {
            return source;
        }
        int end = functionEnd(source, match.end());
        if (end < 0) {
            return source;
        }
        var emission = Pattern.compile("\\blighting\\s*\\+=\\s*material\\.emission\\s*\\*\\s*emission_scale\\s*;")
            .matcher(source);
        if (!emission.find(match.end()) || emission.start() >= end) {
            return source;
        }
        var output = new StringBuilder(source);
        output.insert(emission.start(), """
            vec3 adPhotonRgb = ad_iris_rgb(scene_pos);
            vec3 adPhotonLight = vec3(
                get_blocklight_falloff(adPhotonRgb.r, light_levels.y, ao),
                get_blocklight_falloff(adPhotonRgb.g, light_levels.y, ao),
                get_blocklight_falloff(adPhotonRgb.b, light_levels.y, ao)
            );
            float adPhotonPeak = max(adPhotonRgb.r, max(adPhotonRgb.g, adPhotonRgb.b));
            if (adPhotonPeak > 0.0001) {
                lighting += max(adPhotonLight, vec3(0.0)) * blocklight_scale * directional_lighting;
            }
            """);
        return applied(output, match.start(), helper);
    }

    private static String patchFog(String source) {
        if (source.contains("AD_IrisCoastalFog")) {
            return source;
        }
        var fog = FOG.matcher(source);
        if (!fog.find()) {
            return patchOtherFog(source);
        }
        var output = new StringBuilder(source);
        output.insert(fog.end(), """

                if (!isReflection && AD_IrisCoastalFog > 0.0) {
                    float adDistance = max(lViewPos - 4.0, 0.0) / 68.0;
                    float adFog = (1.0 - exp(-3.0 * adDistance * adDistance)) * AD_IrisCoastalFog;
                    color.rgb = mix(color.rgb, vec3(0.30, 0.34, 0.36), clamp(adFog, 0.0, 1.0));
                }
            """);
        output.insert(fog.start(), "uniform float AD_IrisCoastalFog;\n");
        IrisRgbVolume.invalidatePrograms();
        fogPatched = true;
        return output.toString();
    }

    private static String patchOtherFog(String source) {
        String[][] adapters = {
            {
                "\\bvoid\\s+NormalFog\\s*\\(\\s*inout\\s+vec3\\s+color\\s*,\\s*vec3\\s+viewPos\\s*\\)\\s*\\{",
                "length(viewPos)" },
            {
                "\\bvoid\\s+getNormalFog\\s*\\(\\s*inout\\s+vec3\\s+color\\s*,[^)]*\\bfloat\\s+lViewPos\\b[^)]*\\)\\s*\\{",
                "lViewPos" }
        };
        for (var adapter : adapters) {
            var match = Pattern.compile(adapter[0]).matcher(source);
            if (!match.find()) {
                continue;
            }
            int end = functionEnd(source, match.end());
            if (end < 0) {
                continue;
            }
            var result = new StringBuilder(source);
            result.insert(
                end,
                "\n    color = mix(color, vec3(0.30, 0.34, 0.36), ad_coastal_density(" + adapter[1] + "));\n"
            );
            result.insert(match.start(), coastalHelper());
            return fogResult(result);
        }
        var photon = Pattern.compile(
            "\\bvec4\\s+common_fog\\s*\\(\\s*float\\s+view_dist\\s*,\\s*(?:const\\s+)?bool\\s+sky\\s*\\)\\s*\\{"
        ).matcher(source);
        if (photon.find()) {
            int end = functionEnd(source, photon.end());
            if (end >= 0) {
                var body = source.substring(photon.end(), end);
                var changed = body.replaceAll(
                    "\\breturn\\s+fog\\s*;",
                    "float adFog = ad_coastal_density(view_dist);\n    fog.rgb = mix(fog.rgb, vec3(0.30, 0.34, 0.36), adFog);\n    fog.a *= 1.0 - adFog;\n    return fog;"
                );
                if (!changed.equals(body)) {
                    var result = new StringBuilder(source);
                    result.replace(photon.end(), end, changed);
                    result.insert(photon.start(), coastalHelper());
                    return fogResult(result);
                }
            }
        }
        var bliss = Pattern.compile(
            "\\bvec4\\s+GetVolumetricFog\\s*\\(\\s*vec3\\s+viewPosition\\s*,[^)]*\\bAveragedAmbientColor\\b[^)]*\\)\\s*\\{"
        ).matcher(source);
        if (bliss.find()) {
            int end = functionEnd(source, bliss.end());
            if (end >= 0) {
                var body = source.substring(bliss.end(), end);
                var changed = body.replaceAll(
                    "\\breturn\\s+vec4\\s*\\(\\s*color\\s*,\\s*totalAbsorbance\\s*\\)\\s*;",
                    "float adFog = ad_coastal_density(length(viewPosition));\n    return vec4(mix(color, vec3(0.30, 0.34, 0.36), adFog), totalAbsorbance * (1.0 - adFog));"
                );
                if (!changed.equals(body)) {
                    var result = new StringBuilder(source);
                    result.replace(bliss.end(), end, changed);
                    result.insert(bliss.start(), coastalHelper());
                    return fogResult(result);
                }
            }
        }
        return source;
    }

    private static int functionEnd(String source, int start) {
        int depth = 1;
        for (int i = start; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}' && --depth == 0) {
                return i;
            }
        }
        return -1;
    }

    private static String coastalHelper() {
        return """
            uniform float AD_IrisCoastalFog;
            float ad_coastal_density(float distanceToCamera) {
                float d = max(distanceToCamera - 4.0, 0.0) / 68.0;
                return clamp((1.0 - exp(-3.0 * d * d)) * AD_IrisCoastalFog, 0.0, 1.0);
            }
            """;
    }

    private static String fogResult(StringBuilder result) {
        IrisRgbVolume.invalidatePrograms();
        fogPatched = true;
        return result.toString();
    }
}
