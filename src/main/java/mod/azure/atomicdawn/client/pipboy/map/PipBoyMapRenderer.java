package mod.azure.atomicdawn.client.pipboy.map;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.client.helper.ADGuiGraphics;
import mod.azure.atomicdawn.client.pipboy.PipBoyTheme;
import mod.azure.atomicdawn.network.PipBoyMapRequestPayload;
import mod.azure.atomicdawn.network.PipBoyMapTilePayload;

public final class PipBoyMapRenderer {

    public static final int[] ZOOMS = { 1, 2, 4, 8 };

    private static final int UNKNOWN = 0;

    private static final int CEILING_SCAN = 64;

    private static final int DIRTY_BUDGET = 2400;

    private static final int SWEEP_BUDGET = 600;

    private static final int MAX_TILES = 4096;

    private static final int MAX_PENDING = 8;

    private static final int REQUEST_BUDGET = 2;

    private static final long REQUEST_TIMEOUT = 5_000_000_000L;

    private static final long TILE_REFRESH = 300_000_000_000L;

    private static final long MISSING_REFRESH = 30_000_000_000L;

    private record Tile(
        int[] samples,
        long received
    ) {}

    private final Map<PipBoyMapRequestPayload, Tile> tiles = new LinkedHashMap<>(128, 0.75F, true);

    private final Map<PipBoyMapRequestPayload, Long> pending = new HashMap<>();

    @Nullable
    private ClientLevel activeLevel;

    private int slice = PipBoyMapRequestPayload.SURFACE;

    private int cols;

    private int rows;

    private int[] colors = new int[0];

    private boolean[] dirty = new boolean[0];

    private int sweep;

    private int originX = Integer.MIN_VALUE;

    private int originZ = Integer.MIN_VALUE;

    private int appliedZoom = -1;

    private boolean appliedColor;

    private int appliedHue;

    @Nullable
    private ResourceKey<Level> dimension;

    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    private static final Identifier TEXTURE_ID = AtomicDawn.id("pipboy_map");

    @Nullable
    private TextureResources texture;

    private int textureWidth;

    private int textureHeight;

    private boolean textureDirty = true;

    private int textureUnknown;

    public int zoomIndex = 1;

    public int panX;

    public int panZ;

    public int zoom() {
        return ZOOMS[Math.clamp(zoomIndex, 0, ZOOMS.length - 1)];
    }

    public int originX() {
        return originX;
    }

    public int originZ() {
        return originZ;
    }

    public int cols() {
        return cols;
    }

    public int rows() {
        return rows;
    }

    public void resize(int newCols, int newRows) {
        if (newCols == cols && newRows == rows) {
            return;
        }
        cols = Math.max(1, newCols);
        rows = Math.max(1, newRows);
        colors = new int[cols * rows];
        dirty = new boolean[cols * rows];
        Arrays.fill(dirty, true);
        originX = Integer.MIN_VALUE;
        sweep = 0;
        textureDirty = true;
    }

    public void center() {
        panX = 0;
        panZ = 0;
    }

    public void update(ClientLevel level, LocalPlayer player) {
        if (cols == 0 || rows == 0) {
            return;
        }
        var zoom = zoom();
        if (activeLevel != level) {
            reset();
            activeLevel = level;
        }
        var nextSlice = level.dimensionType().hasCeiling()
            ? Math.clamp(Mth.floor(player.getY()), level.getMinY(), level.getMaxY() - 1)
            : PipBoyMapRequestPayload.SURFACE;
        if (slice != nextSlice) {
            slice = nextSlice;
            invalidate();
        }
        var colorMode = AtomicDawn.CONFIG.client.pipboy.display.PIPBOY_MAP_COLOR;
        var hue = PipBoyTheme.text();
        if (level.dimension() != dimension || zoom != appliedZoom || colorMode != appliedColor || hue != appliedHue) {
            dimension = level.dimension();
            appliedZoom = zoom;
            appliedColor = colorMode;
            appliedHue = hue;
            invalidate();
        }
        var centerX = Math.floorDiv(Mth.floor(player.getX()) + panX, zoom) * zoom;
        var centerZ = Math.floorDiv(Mth.floor(player.getZ()) + panZ, zoom) * zoom;
        var newOriginX = centerX - (cols / 2) * zoom;
        var newOriginZ = centerZ - (rows / 2) * zoom;
        if (originX == Integer.MIN_VALUE) {
            originX = newOriginX;
            originZ = newOriginZ;
            invalidate();
        } else if (newOriginX != originX || newOriginZ != originZ) {
            shift((newOriginX - originX) / zoom, (newOriginZ - originZ) / zoom);
            originX = newOriginX;
            originZ = newOriginZ;
        }

        requestTiles(level);
        var hasCeiling = level.dimensionType().hasCeiling();
        var playerY = Mth.floor(player.getY());
        var budget = DIRTY_BUDGET;
        for (var i = 0; i < dirty.length && budget > 0; i++) {
            if (dirty[i]) {
                set(i, sample(level, i % cols, i / cols, hasCeiling, playerY));
                dirty[i] = false;
                budget--;
            }
        }
        for (var n = 0; n < SWEEP_BUDGET; n++) {
            sweep = (sweep + 1) % colors.length;
            if (!dirty[sweep]) {
                set(sweep, sample(level, sweep % cols, sweep / cols, hasCeiling, playerY));
            }
        }
    }

    private void set(int index, int color) {
        if (colors[index] != color) {
            colors[index] = color;
            textureDirty = true;
        }
    }

    private void invalidate() {
        Arrays.fill(colors, UNKNOWN);
        Arrays.fill(dirty, true);
        textureDirty = true;
    }

    private void shift(int dx, int dz) {
        if (Math.abs(dx) >= cols || Math.abs(dz) >= rows) {
            invalidate();
            return;
        }
        var nextColors = new int[colors.length];
        var nextDirty = new boolean[dirty.length];
        Arrays.fill(nextDirty, true);
        for (var row = 0; row < rows; row++) {
            var sourceRow = row + dz;
            if (sourceRow < 0 || sourceRow >= rows) {
                continue;
            }
            for (var col = 0; col < cols; col++) {
                var sourceCol = col + dx;
                if (sourceCol < 0 || sourceCol >= cols) {
                    continue;
                }
                var from = sourceRow * cols + sourceCol;
                nextColors[row * cols + col] = colors[from];
                nextDirty[row * cols + col] = dirty[from];
            }
        }
        colors = nextColors;
        dirty = nextDirty;
        textureDirty = true;
    }

    private int sample(ClientLevel level, int col, int row, boolean hasCeiling, int playerY) {
        var zoom = zoom();
        var x = originX + col * zoom;
        var z = originZ + row * zoom;
        if (!level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
            var packed = cachedSample(level, x, z);
            if (packed == UNKNOWN) {
                return UNKNOWN;
            }
            var mapColor = MapColor.byId(packed & 0xFF);
            var north = cachedSample(level, x, z - zoom);
            var northY = north == UNKNOWN ? Integer.MIN_VALUE : north >> 8;
            if (level.getChunkSource().hasChunk(x >> 4, (z - zoom) >> 4)) {
                northY = surface(level, x, z - zoom, hasCeiling, playerY);
            }
            return displayColor(mapColor, packed >> 8, northY);
        }
        var y = surface(level, x, z, hasCeiling, playerY);
        if (y == Integer.MIN_VALUE) {
            return UNKNOWN;
        }
        cursor.set(x, y, z);
        var state = level.getBlockState(cursor);
        var mapColor = state.getMapColor(level, cursor);
        if (mapColor == MapColor.NONE) {
            return UNKNOWN;
        }
        var north = Integer.MIN_VALUE;
        if (level.getChunkSource().hasChunk(x >> 4, (z - zoom) >> 4)) {
            north = surface(level, x, z - zoom, hasCeiling, playerY);
        } else {
            var packed = cachedSample(level, x, z - zoom);
            if (packed != UNKNOWN) {
                north = packed >> 8;
            }
        }
        return displayColor(mapColor, y, north);
    }

    private int displayColor(MapColor mapColor, int y, int north) {
        var shade = north == Integer.MIN_VALUE ? 1F : y > north ? 1.15F : y < north ? 0.78F : 1F;
        if (mapColor == MapColor.WATER) {
            shade *= 0.9F;
        }
        var rgb = mapColor.col;
        var r = (rgb >> 16) & 0xFF;
        var g = (rgb >> 8) & 0xFF;
        var b = rgb & 0xFF;
        if (appliedColor) {
            return 0xFF000000 | channel(r * shade) << 16 | channel(g * shade) << 8 | channel(b * shade);
        }
        var luminance = (0.3F * r + 0.59F * g + 0.11F * b) / 255F * shade;
        var factor = 0.18F + 0.82F * Math.clamp(luminance, 0F, 1.2F);
        var hr = (appliedHue >> 16) & 0xFF;
        var hg = (appliedHue >> 8) & 0xFF;
        var hb = appliedHue & 0xFF;
        return 0xFF000000 | channel(hr * factor) << 16 | channel(hg * factor) << 8 | channel(hb * factor);
    }

    private PipBoyMapRequestPayload key(ClientLevel level, int chunkX, int chunkZ) {
        return new PipBoyMapRequestPayload(level.dimension().identifier(), chunkX, chunkZ, slice);
    }

    private int cachedSample(ClientLevel level, int x, int z) {
        var tile = tiles.get(key(level, x >> 4, z >> 4));
        if (tile == null || tile.samples().length != PipBoyMapTilePayload.SIZE) {
            return UNKNOWN;
        }
        return tile.samples()[(z & 15) * 16 + (x & 15)];
    }

    public int cachedHeight(ClientLevel level, int x, int z, int fallback) {
        if (level != activeLevel) {
            return fallback;
        }
        var packed = cachedSample(level, x, z);
        return packed == UNKNOWN ? fallback : (packed >> 8) + 1;
    }

    private void requestTiles(ClientLevel level) {
        var now = System.nanoTime();
        pending.values().removeIf(sent -> now - sent >= REQUEST_TIMEOUT);
        var remaining = Math.min(REQUEST_BUDGET, MAX_PENDING - pending.size());
        if (remaining <= 0) {
            return;
        }
        var minX = originX >> 4;
        var minZ = originZ >> 4;
        var maxX = (originX + (cols - 1) * zoom()) >> 4;
        var maxZ = (originZ + (rows - 1) * zoom()) >> 4;
        var centerX = (minX + maxX) / 2;
        var centerZ = (minZ + maxZ) / 2;
        var candidates = new ArrayList<PipBoyMapRequestPayload>();
        for (var z = minZ; z <= maxZ; z++) {
            for (var x = minX; x <= maxX; x++) {
                if (
                    Math.abs((long) x) >= 1_875_000 || Math.abs((long) z) >= 1_875_000
                        || level.getChunkSource().hasChunk(x, z)
                ) {
                    continue;
                }
                var request = key(level, x, z);
                if (pending.containsKey(request)) {
                    continue;
                }
                var tile = tiles.get(request);
                if (tile != null) {
                    var ttl = tile.samples().length == 0 ? MISSING_REFRESH : TILE_REFRESH;
                    if (now - tile.received() < ttl) {
                        continue;
                    }
                }
                candidates.add(request);
            }
        }
        candidates.sort(
            Comparator.comparingInt(
                request -> Math.max(Math.abs(request.chunkX() - centerX), Math.abs(request.chunkZ() - centerZ))
            )
        );
        for (var request : candidates) {
            pending.put(request, now);
            ClientPacketDistributor.sendToServer(request);
            if (--remaining == 0) {
                return;
            }
        }
    }

    public void accept(PipBoyMapTilePayload payload) {
        var request = payload.request();
        if (
            activeLevel == null || Minecraft.getInstance().level != activeLevel
                || !activeLevel.dimension().identifier().equals(request.dimension())
                || pending.remove(request) == null
        ) {
            return;
        }
        tiles.put(request, new Tile(payload.samples(), System.nanoTime()));
        while (tiles.size() > MAX_TILES) {
            tiles.remove(tiles.keySet().iterator().next());
        }
        if (request.slice() != slice || originX == Integer.MIN_VALUE) {
            return;
        }
        var zoom = zoom();
        var minX = request.chunkX() * 16;
        var minZ = request.chunkZ() * 16;
        var firstCol = Math.max(0, -Math.floorDiv(originX - minX, zoom));
        var lastCol = Math.min(cols - 1, Math.floorDiv(minX + 15 - originX, zoom));
        var firstRow = Math.max(0, -Math.floorDiv(originZ - minZ, zoom));
        var lastRow = Math.min(rows - 1, Math.floorDiv(minZ + 15 + zoom - originZ, zoom));
        for (var row = firstRow; row <= lastRow; row++) {
            for (var col = firstCol; col <= lastCol; col++) {
                dirty[row * cols + col] = true;
            }
        }
    }

    public void reset() {
        tiles.clear();
        pending.clear();
        activeLevel = null;
        dimension = null;
        originX = Integer.MIN_VALUE;
        originZ = Integer.MIN_VALUE;
        invalidate();
    }

    private static int channel(float value) {
        return Math.clamp(Math.round(value), 0, 255);
    }

    private int surface(ClientLevel level, int x, int z, boolean hasCeiling, int playerY) {
        if (!hasCeiling) {
            var y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            for (var step = 0; step < 6; step++) {
                cursor.set(x, y - step, z);
                if (level.getBlockState(cursor).getMapColor(level, cursor) != MapColor.NONE) {
                    return y - step;
                }
            }
            return y;
        }
        var airAbove = false;
        for (var step = 0; step < CEILING_SCAN; step++) {
            var y = playerY + 2 - step;
            cursor.set(x, y, z);
            var solid = !level.getBlockState(cursor).isAir();
            if (solid && airAbove) {
                return y;
            }
            airAbove = !solid;
        }
        return Integer.MIN_VALUE;
    }

    public void render(ADGuiGraphics graphics, int x, int y, int cell) {
        if (cols == 0 || rows == 0) {
            return;
        }
        uploadIfNeeded();
        graphics.push();
        graphics.translate(x, y);
        graphics.scale(cell, cell);
        graphics.blit(TEXTURE_ID, 0, 0, 0F, 0F, cols, rows, cols, rows);
        graphics.pop();
    }

    private void uploadIfNeeded() {
        var unknown = PipBoyTheme.panel();
        if (
            texture != null && textureWidth == cols && textureHeight == rows
                && !textureDirty && unknown == textureUnknown
        ) {
            return;
        }
        try (var pixels = new NativeImage(cols, rows, true)) {
            for (var row = 0; row < rows; row++) {
                for (var col = 0; col < cols; col++) {
                    var color = colors[row * cols + col];
                    pixels.setPixel(col, row, color == UNKNOWN ? unknown : color);
                }
            }
            if (texture == null || textureWidth != cols || textureHeight != rows) {
                close();
                texture = TextureResources.from2dImage(() -> "Atomic Dawn Pip-Boy map", pixels);
                textureWidth = cols;
                textureHeight = rows;
                Minecraft.getInstance()
                    .getTextureManager()
                    .registerProvider(TEXTURE_ID, new ExternalTextureProvider(texture));
            } else {
                pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture.texture());
            }
        }
        textureUnknown = unknown;
        textureDirty = false;
    }

    public void close() {
        if (texture != null) {
            Minecraft.getInstance().getTextureManager().release(TEXTURE_ID);
            texture = null;
        }
    }
}
