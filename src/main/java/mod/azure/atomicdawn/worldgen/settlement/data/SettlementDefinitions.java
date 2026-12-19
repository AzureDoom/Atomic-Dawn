package mod.azure.atomicdawn.worldgen.settlement.data;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADRegistryUtil;
import mod.azure.atomicdawn.registry.ADRegistries;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementSpecs;
import mod.azure.atomicdawn.worldgen.settlement.structure.CityDistrictStructure;
import mod.azure.atomicdawn.worldgen.settlement.structure.SettlementStructure;

public final class SettlementDefinitions {

    private static final Map<HolderGetter.Provider, Snapshot> SNAPSHOTS = Collections.synchronizedMap(
        new WeakHashMap<>()
    );

    private SettlementDefinitions() {}

    public static Snapshot get(HolderGetter.Provider access) {
        synchronized (SNAPSHOTS) {
            return SNAPSHOTS.computeIfAbsent(access, Snapshot::build);
        }
    }

    public static final class Snapshot {

        private final Map<String, SettlementType> typeDefinitions = new LinkedHashMap<>();

        private final Map<String, SettlementSpecs.TypeSpec> types = new LinkedHashMap<>();

        private final Map<String, SettlementStyle> styleDefinitions = new LinkedHashMap<>();

        private final Map<String, SettlementSpecs.StyleSpec> styles = new LinkedHashMap<>();

        private final Map<String, BuildingDefinition> buildingDefinitions = new LinkedHashMap<>();

        private final Map<String, SettlementSpecs.BuildingSpec> buildings = new LinkedHashMap<>();

        private final Map<String, SettlementSpecs.OccupationSpec> occupations = new LinkedHashMap<>();

        private final Map<String, DecayProfile> decays = new LinkedHashMap<>();

        private final List<String> errors = new ArrayList<>();

        private final Map<String, String> templateErrors = new ConcurrentHashMap<>();

        private final Map<String, Boolean> templateChecks = new ConcurrentHashMap<>();

        private final Map<String, CityDefinition> cityDefinitions = new LinkedHashMap<>();

        private final Map<String, SettlementSpecs.CitySpec> cities = new LinkedHashMap<>();

        private volatile List<PlacementFamily> placementFamilies;

        public record PlacementFamily(
            RandomSpreadStructurePlacement spread,
            List<Holder<Structure>> structures,
            int envelope,
            int priority,
            SettlementSpecs.CitySpec city,
            TagKey<Biome> cityBiomes
        ) {}

        public List<PlacementFamily> placementFamilies(HolderGetter.Provider access) {
            var cached = placementFamilies;
            if (cached != null) {
                return cached;
            }
            var families = new ArrayList<PlacementFamily>();
            access.getCompleteHolderSetOrThrow(Registries.STRUCTURE_SET).stream().forEach(holder -> {
                var set = holder.value();
                if (!(set.placement() instanceof RandomSpreadStructurePlacement spread)) {
                    return;
                }
                var entries = new ArrayList<Holder<Structure>>();
                var envelope = 0;
                var priority = Integer.MIN_VALUE;
                for (var entry : set.structures()) {
                    if (entry.structure().value() instanceof CityDistrictStructure district) {
                        var city = cities.get(district.cityId().toString());
                        var definition = cityDefinitions.get(district.cityId().toString());
                        if (city != null && definition != null) {
                            families.add(
                                new PlacementFamily(
                                    spread,
                                    List.of(entry.structure()),
                                    city.envelope(),
                                    city.priority(),
                                    city,
                                    definition.biomes()
                                )
                            );
                        }
                        continue;
                    }
                    if (!(entry.structure().value() instanceof SettlementStructure settlement)) {
                        continue;
                    }
                    var spec = types.get(settlement.typeId().toString());
                    if (spec == null) {
                        continue;
                    }
                    entries.add(entry.structure());
                    envelope = Math.max(envelope, spec.envelope());
                    priority = Math.max(priority, spec.priority());
                }
                if (!entries.isEmpty()) {
                    families.add(new PlacementFamily(spread, List.copyOf(entries), envelope, priority, null, null));
                }
            });
            placementFamilies = List.copyOf(families);
            return placementFamilies;
        }

        private static Snapshot build(HolderGetter.Provider access) {
            var snapshot = new Snapshot();
            snapshot.load(access);
            for (var error : snapshot.errors) {
                AtomicDawn.LOGGER.error("[Atomic Dawn settlements] {}", error);
            }
            AtomicDawn.LOGGER.info(
                "[Atomic Dawn settlements] Loaded {} cities, {} types, {} styles, {} buildings, {} occupations, {} decay profiles ({} problems)",
                snapshot.cities.size(),
                snapshot.types.size(),
                snapshot.styles.size(),
                snapshot.buildings.size(),
                snapshot.occupations.size(),
                snapshot.decays.size(),
                snapshot.errors.size()
            );
            return snapshot;
        }

        private void load(HolderGetter.Provider access) {
            var decayRegistry = entries(access, ADRegistries.SETTLEMENT_DECAY);
            decays.putAll(decayRegistry);
            var occupationRegistry = entries(access, ADRegistries.SETTLEMENT_OCCUPATION);
            occupationRegistry.forEach((id, profile) -> {
                var valid = new ArrayList<OccupationProfile.Spawn>();
                for (var spawn : profile.spawns()) {
                    if (BuiltInRegistries.ENTITY_TYPE.containsKey(spawn.entity())) {
                        valid.add(spawn);
                    } else {
                        errors.add(
                            "Occupation " + id + ": spawns.entity '" + spawn.entity()
                                + "' is not a registered entity type"
                        );
                    }
                }
                occupations.put(id, profile.spec(id, valid));
            });
            var buildingRegistry = entries(access, ADRegistries.SETTLEMENT_BUILDING);
            buildingRegistry.forEach((id, definition) -> {
                for (var decay : definition.allowedDecay()) {
                    if (!decays.containsKey(decay.toString())) {
                        errors.add("Building " + id + ": allowed_decay '" + decay + "' does not exist");
                    }
                }
                buildingDefinitions.put(id, definition);
                buildings.put(id, definition.spec(id));
            });
            var styleRegistry = entries(access, ADRegistries.SETTLEMENT_STYLE);
            styleRegistry.forEach((id, style) -> {
                var validBuildings = filter("Style " + id + ": buildings", style.buildings(), buildings);
                var validDecays = filter("Style " + id + ": decay_profiles", style.decayProfiles(), decays);
                var validOccupations = filter("Style " + id + ": occupations", style.occupations(), occupations);
                if (validBuildings.isEmpty()) {
                    errors.add("Style " + id + " has no valid buildings and is disabled");
                    return;
                }
                styleDefinitions.put(id, style);
                styles.put(
                    id,
                    new SettlementSpecs.StyleSpec(
                        id,
                        validBuildings,
                        validDecays,
                        validOccupations,
                        style.terrain().map(SettlementStyle.TerrainOverride::spec).orElse(null)
                    )
                );
            });
            var typeRegistry = entries(access, ADRegistries.SETTLEMENT_TYPE);
            typeRegistry.forEach((id, type) -> {
                var validStyles = filter("Type " + id + ": styles", type.styles(), styles);
                if (validStyles.isEmpty()) {
                    errors.add("Type " + id + " has no valid styles and is disabled");
                    return;
                }
                for (var landmark : type.requiredLandmarks()) {
                    var available = validStyles.stream()
                        .map(entry -> styles.get(entry.id()))
                        .flatMap(style -> style.buildings().stream())
                        .map(entry -> buildings.get(entry.id()))
                        .anyMatch(building -> building != null && building.category().equals(landmark));
                    if (!available) {
                        errors.add(
                            "Type " + id + ": required_landmarks '" + landmark
                                + "' has no building with that category in any of its styles; type disabled"
                        );
                        return;
                    }
                }
                typeDefinitions.put(id, type);
                types.put(id, type.spec(id, validStyles));
            });
            var cityRegistry = entries(access, ADRegistries.SETTLEMENT_CITY);
            cityRegistry.forEach((id, city) -> {
                if (!types.containsKey(city.center().toString())) {
                    errors.add(
                        "City " + id + ": center type '" + city.center() + "' is missing or disabled; city disabled"
                    );
                    return;
                }
                var validDistricts = filter("City " + id + ": districts", city.districts(), types);
                cityDefinitions.put(id, city);
                cities.put(id, city.spec(id, validDistricts));
            });
        }

        private <T> List<SettlementSpecs.Weighted> filter(
            String context,
            List<WeightedId> entries,
            Map<String, T> known
        ) {
            var valid = new ArrayList<SettlementSpecs.Weighted>();
            for (var entry : entries) {
                if (known.containsKey(entry.id().toString())) {
                    valid.add(entry.spec());
                } else {
                    errors.add(context + " references missing id '" + entry.id() + "'");
                }
            }
            return valid;
        }

        private static <T> Map<String, T> entries(HolderGetter.Provider access, ResourceKey<Registry<T>> key) {
            var result = new LinkedHashMap<String, T>();
            access.getCompleteHolderSet(key)
                .ifPresent(
                    registry -> registry.stream()
                        .sorted(Comparator.comparing(a -> a.unwrapKey().orElseThrow().identifier().toString()))
                        .forEach(
                            holder -> result.put(
                                holder.unwrapKey().orElseThrow().identifier().toString(),
                                holder.value()
                            )
                        )
                );
            return result;
        }

        public SettlementSpecs.CitySpec city(String id) {
            return cities.get(id);
        }

        public CityDefinition cityDefinition(String id) {
            return cityDefinitions.get(id);
        }

        public Map<String, SettlementSpecs.CitySpec> cities() {
            return Collections.unmodifiableMap(cities);
        }

        public SettlementType typeDefinition(String id) {
            return typeDefinitions.get(id);
        }

        public SettlementSpecs.TypeSpec type(String id) {
            return types.get(id);
        }

        public Map<String, SettlementSpecs.TypeSpec> types() {
            return Collections.unmodifiableMap(types);
        }

        public SettlementStyle styleDefinition(String id) {
            return styleDefinitions.get(id);
        }

        public Map<String, SettlementSpecs.StyleSpec> styles() {
            return Collections.unmodifiableMap(styles);
        }

        public BuildingDefinition buildingDefinition(String id) {
            return buildingDefinitions.get(id);
        }

        public Map<String, SettlementSpecs.OccupationSpec> occupations() {
            return Collections.unmodifiableMap(occupations);
        }

        public DecayProfile decay(String id) {
            return decays.get(id);
        }

        public List<String> errors() {
            var all = new ArrayList<>(errors);
            all.addAll(templateErrors.values().stream().sorted().toList());
            return all;
        }

        public Map<String, SettlementSpecs.BuildingSpec> buildingsFor(
            SettlementSpecs.TypeSpec type,
            StructureTemplateManager templates
        ) {
            var result = new HashMap<String, SettlementSpecs.BuildingSpec>();
            for (var styleEntry : type.styles()) {
                var style = styles.get(styleEntry.id());
                if (style == null) {
                    continue;
                }
                for (var entry : style.buildings()) {
                    var spec = buildings.get(entry.id());
                    if (spec != null && templateValid(spec, templates)) {
                        result.put(spec.id(), spec);
                    }
                }
            }
            return result;
        }

        public boolean templateValid(SettlementSpecs.BuildingSpec spec, StructureTemplateManager templates) {
            return templateChecks.computeIfAbsent(spec.id(), ignored -> checkTemplate(spec, templates));
        }

        private boolean checkTemplate(SettlementSpecs.BuildingSpec spec, StructureTemplateManager templates) {
            var id = ADRegistryUtil.tryParse(spec.template());
            if (id == null) {
                return reportTemplate(spec, "template id '" + spec.template() + "' is not a valid identifier");
            }
            var template = templates.get(id);
            if (template.isEmpty()) {
                return reportTemplate(spec, "template '" + id + "' could not be found");
            }
            var size = template.get().getSize();
            if (size.getX() != spec.sizeX() || size.getY() != spec.sizeY() || size.getZ() != spec.sizeZ()) {
                return reportTemplate(
                    spec,
                    "declared size [" + spec.sizeX() + ", " + spec.sizeY() + ", " + spec.sizeZ()
                        + "] does not match template '" + id + "' size [" + size
                            .getX() + ", " + size.getY() + ", " + size.getZ() + "]"
                );
            }
            return true;
        }

        private boolean reportTemplate(SettlementSpecs.BuildingSpec spec, String message) {
            var line = "Building " + spec.id() + ": " + message + "; building disabled";
            if (templateErrors.putIfAbsent(spec.id(), line) == null) {
                AtomicDawn.LOGGER.error("[Atomic Dawn settlements] {}", line);
            }
            return false;
        }
    }
}
