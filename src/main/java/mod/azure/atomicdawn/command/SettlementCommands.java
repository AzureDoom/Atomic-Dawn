package mod.azure.atomicdawn.command;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADRegistryUtil;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.worldgen.settlement.data.SettlementDefinitions;
import mod.azure.atomicdawn.worldgen.settlement.integration.SettlementMarkers;
import mod.azure.atomicdawn.worldgen.settlement.integration.SettlementPopulation;
import mod.azure.atomicdawn.worldgen.settlement.planning.Bounds;
import mod.azure.atomicdawn.worldgen.settlement.planning.CityLayout;
import mod.azure.atomicdawn.worldgen.settlement.planning.MarkerPlan;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementNames;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementPlan;
import mod.azure.atomicdawn.worldgen.settlement.structure.SettlementGeneration;
import mod.azure.atomicdawn.worldgen.settlement.structure.SettlementMetrics;
import mod.azure.atomicdawn.worldgen.settlement.structure.SettlementStructure;

public final class SettlementCommands {

    private static final String DEFAULT_TYPE = "atomicdawn:small_town";

    private SettlementCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("atomicdawn")
                .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                .then(
                    Commands.literal("settlement")
                        .then(Commands.literal("inspect").executes(SettlementCommands::inspect))
                        .then(Commands.literal("reset").executes(SettlementCommands::reset))
                        .then(Commands.literal("validate").executes(SettlementCommands::validate))
                        .then(
                            Commands.literal("stats")
                                .executes(SettlementCommands::stats)
                                .then(Commands.literal("reset").executes(context -> {
                                    SettlementMetrics.reset();
                                    return stats(context);
                                }))
                        )
                        .then(
                            Commands.literal("city")
                                .then(
                                    Commands.argument("x", IntegerArgument.integer())
                                        .then(
                                            Commands.argument("z", IntegerArgument.integer())
                                                .executes(SettlementCommands::city)
                                        )
                                )
                        )
                        .then(
                            Commands.literal("plan")
                                .then(
                                    Commands.argument("x", IntegerArgument.integer())
                                        .then(
                                            Commands.argument("z", IntegerArgument.integer())
                                                .executes(context -> plan(context, DEFAULT_TYPE))
                                                .then(
                                                    Commands.argument("type", StringArgument.greedyString())
                                                        .suggests(
                                                            SuggestionProviders.serverOnly(
                                                                (server, context, builder) -> SuggestionContext.suggest(
                                                                    SettlementDefinitions.get(
                                                                        server.registryAccess()
                                                                    ).types().keySet(),
                                                                    builder
                                                                )
                                                            )
                                                        )
                                                        .executes(
                                                            context -> plan(
                                                                context,
                                                                StringArgument.getString(context, "type")
                                                            )
                                                        )
                                                )
                                        )
                                )
                        )
                )
        );
    }

    private static int inspect(CommandContext<CommandSourceStack> context) {
        var source = context.getSource();
        var level = source.getLevel();
        var pos = BlockPos.containing(source.getPosition());
        var hits = ADWorldgenUtil.structuresAt(level, pos, SettlementStructure.SETTLEMENTS);
        var found = 0;
        for (var hit : hits) {
            var info = SettlementPopulation.info(hit.start()).orElse(null);
            if (info == null) {
                continue;
            }
            found++;
            var log = SettlementMarkers.get(level);
            var spawnMarkers = info.markers().stream().filter(marker -> marker.kind() == MarkerPlan.Kind.SPAWN).count();
            var area = info.area();
            var active = SettlementPopulation.active(level, SettlementPopulation.area(hit.start()));
            source.sendSuccess(
                () -> Component.translatable(
                    "commands.atomicdawn.settlement.inspect.name",
                    info.name(),
                    info.markers(MarkerPlan.Kind.WORKSHOP).size(),
                    info.markers(MarkerPlan.Kind.LANDMARK).size(),
                    info.markers(MarkerPlan.Kind.HOTSPOT).size()
                ),
                false
            );
            source.sendSuccess(
                () -> Component.translatable(
                    "commands.atomicdawn.settlement.inspect",
                    info.settlementId(),
                    info.typeId(),
                    info.styleId(),
                    info.occupationId().isEmpty() ? "-" : info.occupationId(),
                    area.minX() + "," + area.minZ() + " -> " + area.maxX() + "," + area.maxZ(),
                    hit.start().getPieces().size(),
                    info.buildingCount(),
                    log.count(info.settlementId()) + "/" + spawnMarkers,
                    active,
                    Long.toHexString(info.planHash()),
                    info.generationVersion()
                ),
                false
            );
        }
        if (found == 0) {
            source.sendFailure(Component.translatable("commands.atomicdawn.settlement.none"));
        }
        return found;
    }

    private static int reset(CommandContext<CommandSourceStack> context) {
        var source = context.getSource();
        var level = source.getLevel();
        var pos = BlockPos.containing(source.getPosition());
        var count = 0;
        for (var hit : ADWorldgenUtil.structuresAt(level, pos, SettlementStructure.SETTLEMENTS)) {
            var info = SettlementPopulation.info(hit.start()).orElse(null);
            if (info != null) {
                SettlementMarkers.reset(level, info.settlementId());
                count++;
                source.sendSuccess(
                    () -> Component.translatable("commands.atomicdawn.settlement.reset", info.settlementId()),
                    true
                );
            }
        }
        if (count == 0) {
            source.sendFailure(Component.translatable("commands.atomicdawn.settlement.none"));
        }
        return count;
    }

    private static int validate(CommandContext<CommandSourceStack> context) {
        var source = context.getSource();
        var snapshot = SettlementDefinitions.get(source.getServer().registryAccess());
        var templates = source.getServer().getStructureTemplateManager();
        snapshot.types().values().forEach(type -> snapshot.buildingsFor(type, templates));
        var errors = snapshot.errors();
        if (errors.isEmpty()) {
            source.sendSuccess(
                () -> Component.translatable("commands.atomicdawn.settlement.valid", snapshot.types().size()),
                false
            );
            return 1;
        }
        source.sendFailure(Component.translatable("commands.atomicdawn.settlement.invalid", errors.size()));
        for (var error : errors) {
            source.sendFailure(Component.literal(" - " + error));
        }
        return 0;
    }

    private static int stats(CommandContext<CommandSourceStack> context) {
        var snapshot = SettlementMetrics.snapshot();
        var rejected = new StringBuilder();
        snapshot.rejected()
            .forEach(
                (reason, count) -> rejected.append(rejected.isEmpty() ? "" : ", ")
                    .append(reason.name().toLowerCase(Locale.ROOT))
                    .append('=')
                    .append(count)
            );
        context.getSource()
            .sendSuccess(
                () -> Component.translatable(
                    "commands.atomicdawn.settlement.stats",
                    snapshot.accepted(),
                    rejected.isEmpty() ? "-" : rejected.toString(),
                    format(snapshot.medianMillis()),
                    format(snapshot.p95Millis()),
                    format(snapshot.maxMillis()),
                    format(snapshot.averagePieces())
                ),
                false
            );
        return 1;
    }

    private static int city(CommandContext<CommandSourceStack> context) {
        var source = context.getSource();
        var level = source.getLevel();
        var snapshot = SettlementDefinitions.get(level.registryAccess());
        if (snapshot.cities().isEmpty()) {
            source.sendFailure(Component.translatable("commands.atomicdawn.settlement.city.disabled"));
            return 0;
        }
        var x = IntegerArgument.getInteger(context, "x");
        var z = IntegerArgument.getInteger(context, "z");
        var view = SettlementGeneration.view(level);
        var found = 0;
        for (var entry : snapshot.cities().entrySet()) {
            var spec = entry.getValue();
            var definition = snapshot.cityDefinition(entry.getKey());
            var districtChunks = spec.districtChunks();
            var cellX = Math.floorDiv(SectionPos.blockToSectionCoord(x) + districtChunks / 2, districtChunks);
            var cellZ = Math.floorDiv(SectionPos.blockToSectionCoord(z) + districtChunks / 2, districtChunks);
            var regionX = Math.floorDiv(cellX, spec.regionCells());
            var regionZ = Math.floorDiv(cellZ, spec.regionCells());
            var city = CityLayout.city(level.getSeed(), spec, regionX, regionZ);
            if (city == null) {
                source.sendSuccess(
                    () -> Component.translatable(
                        "commands.atomicdawn.settlement.city.none",
                        entry.getKey(),
                        regionX,
                        regionZ
                    ),
                    false
                );
                continue;
            }
            found++;
            var validation = CityLayout.validate(city, spec, SettlementGeneration.sampler(view, definition.biomes()));
            var status = validation.valid()
                ? "valid, street level " + validation.baseY()
                : validation.reason().name().toLowerCase(Locale.ROOT) + " " + validation.detail();
            var planned = validation.city();
            var district = validation.valid() && planned.contains(cellX, cellZ)
                ? CityLayout.districtType(planned, spec, cellX, cellZ)
                : "-";
            source.sendSuccess(
                () -> Component.translatable(
                    "commands.atomicdawn.settlement.city",
                    SettlementNames.generate(city.seed()),
                    entry.getKey(),
                    CityLayout.cellCenterBlock(city.centerX(), spec),
                    CityLayout.cellCenterBlock(city.centerZ(), spec),
                    planned.cells().size() + "/" + city.cells().size(),
                    status,
                    district
                ),
                false
            );
        }
        return found;
    }

    private static int plan(CommandContext<CommandSourceStack> context, String type) {
        var source = context.getSource();
        var level = source.getLevel();
        var typeId = ADRegistryUtil.tryParse(type.trim());
        if (typeId == null) {
            source.sendFailure(Component.translatable("commands.atomicdawn.settlement.unknown_type", type));
            return 0;
        }
        var x = IntegerArgument.getInteger(context, "x");
        var z = IntegerArgument.getInteger(context, "z");
        var centerX = (x & ~15) + 8;
        var centerZ = (z & ~15) + 8;
        var started = System.nanoTime();
        var result = SettlementGeneration.plan(
            SettlementGeneration.view(level),
            level.registryAccess(),
            source.getServer().getStructureTemplateManager(),
            level.getSeed(),
            centerX,
            centerZ,
            typeId,
            true
        );
        var millis = format((System.nanoTime() - started) / 1_000_000.0);
        if (!result.isAccepted()) {
            source.sendFailure(
                Component.translatable(
                    "commands.atomicdawn.settlement.plan.rejected",
                    typeId.toString(),
                    centerX,
                    centerZ,
                    result.reason().name().toLowerCase(Locale.ROOT),
                    result.detail(),
                    millis
                )
            );
            return 0;
        }
        var plan = result.plan();
        var file = export(source, plan);
        source.sendSuccess(
            () -> Component.translatable(
                "commands.atomicdawn.settlement.plan.accepted",
                plan.id(),
                plan.styleId(),
                plan.roads().size(),
                plan.buildings().size(),
                plan.occupationId().isEmpty() ? "-" : plan.occupationId(),
                Long.toHexString(plan.hash()),
                millis,
                file
            ),
            false
        );
        return 1;
    }

    private static String export(CommandSourceStack source, SettlementPlan plan) {
        var name = plan.id().replaceAll("[^a-zA-Z0-9_.-]", "_") + ".json";
        var path = source.getServer().getWorldPath(LevelResource.ROOT).resolve("atomicdawn/settlement_plans/" + name);
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(json(plan)));
            return path.toString();
        } catch (IOException exception) {
            AtomicDawn.LOGGER.warn("Could not export settlement plan {}", plan.id(), exception);
            return "-";
        }
    }

    private static JsonObject json(SettlementPlan plan) {
        var root = new JsonObject();
        root.addProperty("id", plan.id());
        root.addProperty("name", plan.name());
        root.addProperty("type", plan.typeId());
        root.addProperty("style", plan.styleId());
        root.addProperty("occupation", plan.occupationId());
        root.addProperty("seed", plan.seed());
        root.addProperty("hash", Long.toHexString(plan.hash()));
        root.addProperty("generation_version", plan.generationVersion());
        root.add("bounds", json(plan.bounds()));
        var center = new JsonArray();
        center.add(plan.centerX());
        center.add(plan.centerY());
        center.add(plan.centerZ());
        root.add("center", center);
        var roads = new JsonArray();
        for (var road : plan.roads()) {
            var entry = new JsonObject();
            entry.addProperty("index", road.index());
            entry.addProperty("kind", road.kind().name().toLowerCase(Locale.ROOT));
            entry.addProperty("axis", road.axis().name().toLowerCase(Locale.ROOT));
            entry.addProperty("street", road.street());
            entry.addProperty("y", road.y());
            entry.addProperty("connections", road.connections());
            entry.add("bounds", json(road.bounds()));
            roads.add(entry);
        }
        root.add("roads", roads);
        var buildings = new JsonArray();
        for (var building : plan.buildings()) {
            var entry = new JsonObject();
            entry.addProperty("index", building.index());
            entry.addProperty("building", building.buildingId());
            entry.addProperty("template", building.templateId());
            entry.addProperty("category", building.category());
            entry.addProperty("rotation", building.rotation());
            entry.addProperty("floor_y", building.y());
            entry.addProperty("facing", building.facing().serializedName());
            entry.addProperty("decay", building.decayId());
            entry.add("bounds", json(building.bounds()));
            buildings.add(entry);
        }
        root.add("buildings", buildings);
        var markers = new JsonArray();
        for (var marker : plan.markers()) {
            var entry = new JsonObject();
            entry.addProperty("id", marker.id());
            entry.addProperty("kind", marker.kind().name().toLowerCase(Locale.ROOT));
            entry.addProperty("x", marker.x());
            entry.addProperty("y", marker.y());
            entry.addProperty("z", marker.z());
            entry.addProperty("entity", marker.entity());
            entry.addProperty("count", marker.count());
            entry.addProperty("building", marker.building());
            markers.add(entry);
        }
        root.add("markers", markers);
        return root;
    }

    private static JsonArray json(Bounds bounds) {
        var array = new JsonArray();
        array.add(bounds.minX());
        array.add(bounds.minZ());
        array.add(bounds.maxX());
        array.add(bounds.maxZ());
        return array;
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
