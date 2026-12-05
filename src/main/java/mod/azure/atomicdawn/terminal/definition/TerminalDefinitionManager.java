package mod.azure.atomicdawn.terminal.definition;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import mod.azure.atomicdawn.AtomicDawn;

public final class TerminalDefinitionManager extends SimplePreparableReloadListener<Map<Identifier, JsonElement>> {

    public static final Identifier ID = AtomicDawn.id("terminals");

    private static final FileToIdConverter LISTER = FileToIdConverter.json("terminals");

    private static volatile Map<Identifier, TerminalDefinition> definitions = Map.of();

    private static volatile int generation;

    private final Consumer<Integer> onApplied;

    public TerminalDefinitionManager(Consumer<Integer> onApplied) {
        this.onApplied = onApplied;
    }

    public static Optional<TerminalDefinition> get(Identifier id) {
        return Optional.ofNullable(definitions.get(id));
    }

    public static Collection<Identifier> ids() {
        return definitions.keySet().stream().sorted().toList();
    }

    public static int generation() {
        return generation;
    }

    public static void clear() {
        definitions = Map.of();
    }

    @Override
    protected @NotNull Map<Identifier, JsonElement> prepare(
        @NotNull ResourceManager manager,
        @NotNull ProfilerFiller profiler
    ) {
        var result = new HashMap<Identifier, JsonElement>();
        for (var entry : LISTER.listMatchingResources(manager).entrySet()) {
            var id = LISTER.fileToId(entry.getKey());
            try (var reader = entry.getValue().openAsReader()) {
                result.put(id, JsonParser.parseReader(reader));
            } catch (Exception exception) {
                AtomicDawn.LOGGER.error("Terminal definition {} could not be read: {}", id, exception.getMessage());
            }
        }
        return result;
    }

    @Override
    protected void apply(
        @NotNull Map<Identifier, JsonElement> prepared,
        @NotNull ResourceManager manager,
        @NotNull ProfilerFiller profiler
    ) {
        var loaded = new HashMap<Identifier, TerminalDefinition>();
        for (var entry : prepared.entrySet()) {
            var id = entry.getKey();
            for (var warning : TerminalDefinitionValidator.unknownFields(entry.getValue())) {
                AtomicDawn.LOGGER.warn("Terminal definition {}: {}", id, warning);
            }
            var parsed = TerminalDefinition.CODEC.parse(JsonOps.INSTANCE, entry.getValue());
            var error = parsed.error();
            if (error.isPresent()) {
                AtomicDawn.LOGGER.error(
                    "Terminal definition {} is invalid and was disabled: {}",
                    id,
                    error.get().message()
                );
                continue;
            }
            var definition = parsed.getOrThrow();
            List<String> problems = TerminalDefinitionValidator.validate(definition);
            if (!problems.isEmpty()) {
                for (var problem : problems) {
                    AtomicDawn.LOGGER.error("Terminal definition {}: {}", id, problem);
                }
                AtomicDawn.LOGGER.error("Terminal definition {} was disabled ({} problem(s))", id, problems.size());
                continue;
            }
            loaded.put(id, definition);
        }
        definitions = Map.copyOf(loaded);
        var next = generation + 1;
        generation = next;
        AtomicDawn.LOGGER.info("Loaded {} terminal definition(s)", loaded.size());
        onApplied.accept(next);
    }
}
