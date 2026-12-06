package mod.azure.atomicdawn.pipboy.location;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADRegistryUtil;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.pipboy.PipBoyNames;
import mod.azure.atomicdawn.pipboy.PipBoyNotifications;
import mod.azure.atomicdawn.quest.QuestService;
import mod.azure.atomicdawn.registry.ADAttachments;
import mod.azure.atomicdawn.special.SpecialLoadout;
import mod.azure.atomicdawn.special.SpecialService;

public final class LocationService {

    public static final TagKey<Structure> PIPBOY_LOCATIONS = TagKey.create(
        Registries.STRUCTURE,
        AtomicDawn.id("pipboy_locations")
    );

    public static final Identifier WAYSTONE = AtomicDawn.id("waystone");

    private static final boolean WAYSTONES_LOADED = ModList.get().isLoaded("waystones");

    private static final int SAME_LOCATION_DISTANCE = 96;

    private LocationService() {}

    public static LocationLog log(ServerPlayer player) {
        return player.getData(ADAttachments.LOCATIONS.get());
    }

    public static void tick(ServerPlayer player) {
        if (player.isSpectator()) {
            return;
        }
        var level = player.level();
        var pos = player.blockPosition();
        var structures = ADRegistryUtil.registry(level.registryAccess(), Registries.STRUCTURE);
        for (var hit : ADWorldgenUtil.structuresAt(level, pos, PIPBOY_LOCATIONS)) {
            var key = structures.getKey(hit.structure().value());
            if (key == null) {
                continue;
            }
            var center = hit.start().getBoundingBox().getCenter();
            discover(player, new DiscoveredLocation(key, level.dimension(), center, level.getGameTime()));
        }
        syncWaystones(player);
    }

    private static boolean isWaystone(DiscoveredLocation location) {
        return location.structure().equals(WAYSTONE);
    }

    private static void syncWaystones(ServerPlayer player) {
        var enabled = WAYSTONES_LOADED && AtomicDawn.CONFIG.common.pipboy.locations.PIPBOY_WAYSTONES;
        var current = enabled ? WaystonesCompat.activated(player) : List.<DiscoveredLocation>of();
        var log = log(player);
        var kept = new ArrayList<DiscoveredLocation>();
        var previous = new ArrayList<DiscoveredLocation>();
        for (var location : log.discovered()) {
            (isWaystone(location) ? previous : kept).add(location);
        }
        var merged = new ArrayList<DiscoveredLocation>(current.size());
        for (var waystone : current) {
            var discoveredAt = waystone.discoveredAt();
            for (var old : previous) {
                if (old.dimension() == waystone.dimension() && old.pos().equals(waystone.pos())) {
                    discoveredAt = old.discoveredAt();
                    break;
                }
            }
            merged.add(
                new DiscoveredLocation(
                    waystone.structure(),
                    waystone.dimension(),
                    waystone.pos(),
                    discoveredAt,
                    waystone.name()
                )
            );
        }
        merged.sort(
            Comparator.<DiscoveredLocation, String>comparing(location -> location.dimension().identifier().toString())
                .thenComparingLong(location -> location.pos().asLong())
        );
        var room = Math.max(0, LocationLog.MAX_DISCOVERED - kept.size());
        if (merged.size() > room) {
            merged = new ArrayList<>(merged.subList(0, room));
        }
        if (merged.equals(previous)) {
            return;
        }
        kept.addAll(merged);
        player.setData(ADAttachments.LOCATIONS.get(), new LocationLog(kept, log.waypoints()));
    }

    public static void discover(ServerPlayer player, DiscoveredLocation location) {
        var log = log(player);
        for (var existing : log.discovered()) {
            if (
                existing.structure().equals(location.structure()) && existing.dimension() == location.dimension()
                    && existing.pos().closerThan(location.pos(), SAME_LOCATION_DISTANCE)
            ) {
                return;
            }
        }
        if (log.discovered().size() >= LocationLog.MAX_DISCOVERED) {
            return;
        }
        player.setData(ADAttachments.LOCATIONS.get(), log.withDiscovered(location));
        PipBoyNotifications.send(
            player,
            PipBoyNotifications.Kind.LOCATION_DISCOVERED,
            0,
            location.name().isEmpty() ? PipBoyNames.key("location", location.structure()) : location.name()
        );
        int xp = AtomicDawn.CONFIG.common.pipboy.locations.PIPBOY_DISCOVERY_XP;
        if (xp > 0) {
            SpecialService.awardXp(player, xp);
        }
        QuestService.evaluate(player);
    }

    public static void addWaypoint(ServerPlayer player, BlockPos pos, String name, int color) {
        var log = log(player);
        if (
            log.waypoints().size() >= Math.min(
                AtomicDawn.CONFIG.common.pipboy.locations.PIPBOY_MAX_WAYPOINTS,
                LocationLog.MAX_WAYPOINTS
            )
        ) {
            return;
        }
        var level = player.level();
        if (!level.getWorldBorder().isWithinBounds(pos)) {
            return;
        }
        var clamped = new BlockPos(pos.getX(), Math.clamp(pos.getY(), level.getMinY(), level.getMaxY()), pos.getZ());
        var list = new ArrayList<>(log.waypoints());
        list.add(new Waypoint(name, level.dimension(), clamped, color));
        player.setData(ADAttachments.LOCATIONS.get(), log.withWaypoints(list));
    }

    public static void removeWaypoint(ServerPlayer player, int index) {
        var log = log(player);
        if (index < 0 || index >= log.waypoints().size()) {
            return;
        }
        var list = new ArrayList<>(log.waypoints());
        list.remove(index);
        player.setData(ADAttachments.LOCATIONS.get(), log.withWaypoints(list));
    }

    public static void renameWaypoint(ServerPlayer player, int index, String name) {
        var log = log(player);
        if (index < 0 || index >= log.waypoints().size()) {
            return;
        }
        var list = new ArrayList<>(log.waypoints());
        list.set(index, list.get(index).withName(SpecialLoadout.sanitizeName(name)));
        player.setData(ADAttachments.LOCATIONS.get(), log.withWaypoints(list));
    }

    public static void recolorWaypoint(ServerPlayer player, int index, int color) {
        var log = log(player);
        if (index < 0 || index >= log.waypoints().size()) {
            return;
        }
        var list = new ArrayList<>(log.waypoints());
        list.set(index, list.get(index).withColor(color));
        player.setData(ADAttachments.LOCATIONS.get(), log.withWaypoints(list));
    }
}
