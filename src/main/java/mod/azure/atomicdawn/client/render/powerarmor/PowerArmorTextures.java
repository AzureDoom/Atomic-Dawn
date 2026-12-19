package mod.azure.atomicdawn.client.render.powerarmor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;
import mod.azure.atomicdawn.powerarmor.PowerArmorPaint;

public final class PowerArmorTextures {

    public record Sheet(
        String name,
        Identifier texture,
        Identifier model
    ) {}

    public static final Sheet FRAME = new Sheet(
        "frame",
        AtomicDawn.id("textures/entity/power_armor/power_armor.png"),
        PowerArmorRenderer.MODEL
    );

    public static final Identifier TEXTURE = FRAME.texture();

    private static final int MAX_CACHED = 64;

    private static final byte UNPAINTED = -1;

    private static final Map<String, Sheet> SETS = new HashMap<>();

    private static final Map<String, SheetData> DATA = new HashMap<>();

    private static final Map<String, Identifier> CACHE = new LinkedHashMap<>(16, 0.75F, true);

    private static int created;

    private static final class SheetData {

        @Nullable
        NativeImage base;

        byte @Nullable [] zones;

        final boolean[] used = new boolean[PowerArmorPaint.ZONE_COUNT];

        boolean failed;
    }

    private PowerArmorTextures() {}

    public static Sheet sheet(String set) {
        return SETS.computeIfAbsent(
            set,
            name -> new Sheet(
                name,
                AtomicDawn.id("textures/entity/power_armor/power_armor_" + name + ".png"),
                AtomicDawn.id("geo/entity/power_armor_" + name + ".geo.json")
            )
        );
    }

    public static Identifier texture(@Nullable PowerArmorEntity armor) {
        if (armor == null) {
            return TEXTURE;
        }
        return texture(FRAME, PowerArmorPaint.colors(armor));
    }

    public static Identifier texture(Sheet sheet, int[] colors) {
        var data = load(sheet);
        if (data == null) {
            return sheet.texture();
        }
        var key = key(sheet, data, colors);
        if (key == null) {
            return sheet.texture();
        }
        var cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        var made = create(key, data, colors);
        return made == null ? sheet.texture() : made;
    }

    @Nullable
    private static String key(Sheet sheet, SheetData data, int[] colors) {
        var builder = new StringBuilder(sheet.name()).append(':');
        var painted = false;
        for (var zone = 0; zone < colors.length; zone++) {
            if (!data.used[zone]) {
                continue;
            }
            var color = colors[zone];
            painted |= color != PowerArmorPaint.NONE;
            builder.append(
                color == PowerArmorPaint.NONE ? "x" : String.format(Locale.ROOT, "%06x", color & 0xFFFFFF)
            );
            builder.append('_');
        }
        return painted ? builder.toString() : null;
    }

    @Nullable
    private static SheetData load(Sheet sheet) {
        var data = DATA.computeIfAbsent(sheet.name(), ignored -> new SheetData());
        if (data.failed) {
            return null;
        }
        if (data.base != null && data.zones != null) {
            return data;
        }
        var resources = Minecraft.getInstance().getResourceManager();
        try (var stream = resources.getResource(sheet.texture()).orElseThrow().open()) {
            data.base = NativeImage.read(stream);
        } catch (IOException | RuntimeException exception) {
            AtomicDawn.LOGGER.warn(
                "Power armor paint disabled for {}: could not load {}",
                sheet.name(),
                sheet.texture()
            );
            data.failed = true;
            return null;
        }
        try (var reader = resources.getResource(sheet.model()).orElseThrow().openAsReader()) {
            data.zones = buildZones(
                JsonParser.parseReader(reader).getAsJsonObject(),
                data.base.getWidth(),
                data.base.getHeight(),
                data.used
            );
            return data;
        } catch (IOException | RuntimeException exception) {
            AtomicDawn.LOGGER.warn("Power armor paint disabled for {}: could not read {}", sheet.name(), sheet.model());
            data.failed = true;
            return null;
        }
    }

    private static byte[] buildZones(JsonObject geo, int width, int height, boolean[] used) {
        var result = new byte[width * height];
        Arrays.fill(result, UNPAINTED);
        var geometry = geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        var description = geometry.getAsJsonObject("description");
        var scaleU = width / description.get("texture_width").getAsFloat();
        var scaleV = height / description.get("texture_height").getAsFloat();
        var parents = new HashMap<String, String>();
        var bones = geometry.getAsJsonArray("bones");
        for (var element : bones) {
            var bone = element.getAsJsonObject();
            if (bone.has("parent")) {
                parents.put(bone.get("name").getAsString(), bone.get("parent").getAsString());
            }
        }
        var conflicts = 0;
        for (var element : bones) {
            var bone = element.getAsJsonObject();
            if (!bone.has("cubes")) {
                continue;
            }
            var zone = zone(bone.get("name").getAsString(), parents);
            if (zone == UNPAINTED) {
                continue;
            }
            for (var cube : bone.getAsJsonArray("cubes")) {
                for (var rect : rects(cube.getAsJsonObject())) {
                    conflicts += mark(result, width, height, rect, scaleU, scaleV, (byte) zone);
                    used[zone] = true;
                }
            }
        }
        if (conflicts > 0) {
            AtomicDawn.LOGGER.warn(
                "Power armor model shares {} texture pixels between paint zones; give each zone its own UVs",
                conflicts
            );
        }
        return result;
    }

    private static int zone(String name, Map<String, String> parents) {
        var current = name;
        while (current != null) {
            if (current.endsWith("_unpainted") || current.equals(PowerArmorModelParts.CORE_BONE)) {
                return UNPAINTED;
            }
            if (current.equals("rider") || current.startsWith("rider_")) {
                return UNPAINTED;
            }
            var piece = PowerArmorModelParts.piece(current);
            if (piece != null) {
                var layer = current.contains("_trim") ? PowerArmorPaint.Layer.TRIM : PowerArmorPaint.Layer.PLATE;
                return PowerArmorPaint.zone(piece.slot(), layer);
            }
            current = parents.get(current);
        }
        return PowerArmorPaint.FRAME_ZONE;
    }

    private static float[][] rects(JsonObject cube) {
        var uv = cube.get("uv");
        if (uv == null) {
            return new float[0][];
        }
        if (uv.isJsonObject()) {
            var faces = uv.getAsJsonObject();
            var out = new float[faces.size()][];
            var i = 0;
            for (var entry : faces.entrySet()) {
                var face = entry.getValue().getAsJsonObject();
                var origin = face.getAsJsonArray("uv");
                var size = face.has("uv_size") ? face.getAsJsonArray("uv_size") : null;
                var u = origin.get(0).getAsFloat();
                var v = origin.get(1).getAsFloat();
                var w = size == null ? 0F : size.get(0).getAsFloat();
                var h = size == null ? 0F : size.get(1).getAsFloat();
                out[i++] = new float[] {
                    Math.min(u, u + w),
                    Math.min(v, v + h),
                    Math.max(u, u + w),
                    Math.max(v, v + h) };
            }
            return out;
        }
        JsonArray origin = uv.getAsJsonArray();
        JsonArray size = cube.getAsJsonArray("size");
        var u = origin.get(0).getAsFloat();
        var v = origin.get(1).getAsFloat();
        var w = (float) Math.floor(component(size, 0));
        var h = (float) Math.floor(component(size, 1));
        var d = (float) Math.floor(component(size, 2));
        return new float[][] {
            { u + d, v, u + d + w + w, v + d },
            { u, v + d, u + d + w + d + w, v + d + h } };
    }

    private static float component(JsonArray array, int index) {
        JsonElement element = array.get(index);
        return element.getAsFloat() + 1.0E-4F;
    }

    private static int mark(byte[] zones, int width, int height, float[] rect, float su, float sv, byte zone) {
        var x1 = Math.max(0, (int) Math.floor(rect[0] * su));
        var y1 = Math.max(0, (int) Math.floor(rect[1] * sv));
        var x2 = Math.min(width, (int) Math.ceil(rect[2] * su));
        var y2 = Math.min(height, (int) Math.ceil(rect[3] * sv));
        var conflicts = 0;
        for (var y = y1; y < y2; y++) {
            for (var x = x1; x < x2; x++) {
                var index = y * width + x;
                var existing = zones[index];
                if (existing == UNPAINTED) {
                    zones[index] = zone;
                } else if (existing != zone) {
                    conflicts++;
                }
            }
        }
        return conflicts;
    }

    @Nullable
    private static Identifier create(String key, SheetData data, int[] colors) {
        var base = data.base;
        var zones = data.zones;
        if (base == null || zones == null) {
            return null;
        }
        var width = base.getWidth();
        var height = base.getHeight();
        var id = AtomicDawn.id("dynamic/power_armor/" + Integer.toHexString(key.hashCode()) + "_" + created++);
        try (var pixels = new NativeImage(width, height, true)) {
            for (var y = 0; y < height; y++) {
                for (var x = 0; x < width; x++) {
                    var argb = base.getPixel(x, y);
                    var zone = zones[y * width + x];
                    if (zone != UNPAINTED && colors[zone] != PowerArmorPaint.NONE && (argb >>> 24) > 0) {
                        argb = tint(argb, colors[zone]);
                    }
                    pixels.setPixel(x, y, argb);
                }
            }
            var texture = TextureResources.from2dImage(() -> "Atomic Dawn power armor paint", pixels);
            Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
        }
        CACHE.put(key, id);
        if (CACHE.size() > MAX_CACHED) {
            var eldest = CACHE.entrySet().iterator().next();
            Minecraft.getInstance().getTextureManager().release(eldest.getValue());
            CACHE.remove(eldest.getKey());
        }
        return id;
    }

    private static int tint(int argb, int color) {
        var a = argb >>> 24;
        var r = (argb >> 16) & 0xFF;
        var g = (argb >> 8) & 0xFF;
        var b = argb & 0xFF;
        var luminance = (r * 0.3F + g * 0.59F + b * 0.11F) / 255F;
        var shade = 0.35F + luminance * 0.9F;
        var tr = Math.min(255, Math.round(((color >> 16) & 0xFF) * shade));
        var tg = Math.min(255, Math.round(((color >> 8) & 0xFF) * shade));
        var tb = Math.min(255, Math.round((color & 0xFF) * shade));
        return a << 24 | tr << 16 | tg << 8 | tb;
    }

    public static void clear() {
        var manager = Minecraft.getInstance().getTextureManager();
        CACHE.values().forEach(manager::release);
        CACHE.clear();
        for (var data : DATA.values()) {
            if (data.base != null) {
                data.base.close();
            }
        }
        DATA.clear();
    }
}
