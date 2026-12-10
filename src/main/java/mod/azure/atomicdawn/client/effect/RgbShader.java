package mod.azure.atomicdawn.client.effect;

public final class RgbShader {

    private static final String GLSL = """
        uniform samplerBuffer AtomicDawnLightVolume;

        float ad_header(int index) {
            vec4 b = round(texelFetch(AtomicDawnLightVolume, index) * 255.0);
            return (dot(b.xyz, vec3(1.0, 256.0, 65536.0)) - 8388608.0) / 256.0;
        }

        vec3 ad_cell(ivec3 p, int size) {
            if (any(lessThan(p, ivec3(0))) || any(greaterThanEqual(p, ivec3(size)))) return vec3(0.0);
            return texelFetch(AtomicDawnLightVolume, 4 + p.x + size * (p.z + size * p.y)).rgb;
        }

        vec3 ad_rgb(vec3 position) {
            int size = int(ad_header(3));
            if (size != 64) return vec3(0.0);
            vec3 p = position - vec3(ad_header(0), ad_header(1), ad_header(2)) - vec3(0.5);
            ivec3 base = ivec3(floor(p));
            vec3 f = fract(p);
            vec3 result = vec3(0.0);
            for (int i = 0; i < 8; i++) {
                ivec3 offset = ivec3(i & 1, (i >> 1) & 1, (i >> 2) & 1);
                vec3 w = mix(vec3(1.0) - f, f, vec3(offset));
                result += ad_cell(base + offset, size) * w.x * w.y * w.z;
            }
            return result;
        }

        vec4 ad_light(sampler2D lightmap, ivec2 uv, vec3 position, vec4 original) {
            vec3 rgb = ad_rgb(position);
            if (max(rgb.r, max(rgb.g, rgb.b)) <= 0.0) return original;
            int skyLevel = clamp(uv.y / 16, 0, 15);
            vec3 sky = texelFetch(lightmap, ivec2(0, skyLevel), 0).rgb;
            vec3 dynamic = vec3(0.0);
            for (int i = 0; i < 3; i++) {
                float level = rgb[i] * 15.0;
                vec3 lo = texelFetch(lightmap, ivec2(int(floor(level)), skyLevel), 0).rgb;
                vec3 hi = texelFetch(lightmap, ivec2(int(ceil(level)), skyLevel), 0).rgb;
                dynamic[i] = max(0.0, mix(lo[i], hi[i], fract(level)) - sky[i]);
            }
            return vec4(max(original.rgb, sky + dynamic), original.a);
        }
        """;

    private RgbShader() {}

    public static String patch(String name, String source) {
        if (
            LightingBackend.canInstallSodium() && source != null && name.startsWith("sodium:")
                && source.contains("vec3 position = (_vert_position + translation) - u_CameraOffset;")
                && source.contains("v_Color = _vert_color * texture(u_LightTex, _vert_tex_light_coord);")
                && !source.contains("AtomicDawnLightVolume")
        ) {
            int main = source.indexOf("void main(");
            if (main >= 0) {
                var changed = source.replace(
                    "v_Color = _vert_color * texture(u_LightTex, _vert_tex_light_coord);",
                    """
                        vec4 adOriginal = texture(u_LightTex, _vert_tex_light_coord);
                        vec3 adRgb = ad_rgb(position);
                        float adPeak = max(adRgb.r, max(adRgb.g, adRgb.b));
                        if (adPeak > 0.0001) {
                            float adSky = clamp((_vert_tex_light_coord.y * 16.0 - 0.5) / 15.0, 0.0, 1.0);
                            float adWeight = clamp(adPeak * 2.0, 0.0, 1.0) / (1.0 + adSky);
                            adOriginal.rgb *= mix(vec3(1.0), adRgb / adPeak, adWeight);
                            adOriginal = ad_light(u_LightTex, ivec2(_vert_tex_light_coord * 256.0), position, adOriginal);
                        }
                        v_Color = _vert_color * adOriginal;
                        """
                );
                LightingBackend.sodiumPatched();
                return changed.substring(0, main) + GLSL + "\n" + changed.substring(main);
            }
        }
        if (!LightingBackend.canInstallNative() || source == null || source.contains("AtomicDawnLightVolume")) {
            return source;
        }
        int main = source.indexOf("void main(");
        if (main < 0) {
            return source;
        }
        String changed = source;
        if (source.contains("vec3 pos =") && source.contains("vertexColor = Color *")) {
            changed = changed.replace(
                "vertexColor = Color * sample_lightmap(Sampler2, UV2);",
                "vertexColor = Color * ad_light(Sampler2, UV2, pos, sample_lightmap(Sampler2, UV2));"
            );
            changed = changed.replace(
                "vertexColor = Color * minecraft_sample_lightmap(Sampler2, UV2);",
                "vertexColor = Color * ad_light(Sampler2, UV2, pos, minecraft_sample_lightmap(Sampler2, UV2));"
            );
            if (!changed.equals(source)) {
                LightingBackend.terrainPatched();
            }
        } else if (
            source.contains("ProjMat") && source.contains("Position") && source.contains("UV2") && source.contains(
                "Sampler2"
            ) && (source.contains("fog_spherical_distance(Position)") || source.contains("fog_distance(Position")
                || source.contains("IViewRotMat"))
        ) {
            String position = source.contains("IViewRotMat") ? "IViewRotMat * Position" : "Position";
            for (
                String sample : new String[] {
                    "sample_lightmap(Sampler2, UV2)",
                    "minecraft_sample_lightmap(Sampler2, UV2)",
                    "texelFetch(Sampler2, UV2 / 16, 0)" }
            ) {
                changed = changed.replace(
                    sample,
                    "((ProjMat[2][3] < -0.5) ? ad_light(Sampler2, UV2, " + position + ", " + sample + ") : " + sample
                        + ")"
                );
            }
        }
        return changed.equals(source) ? source : changed.substring(0, main) + GLSL + "\n" + changed.substring(main);
    }
}
