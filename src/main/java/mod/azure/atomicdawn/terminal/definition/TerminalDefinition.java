package mod.azure.atomicdawn.terminal.definition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;

import java.util.Map;
import java.util.Optional;

import mod.azure.atomicdawn.terminal.action.TerminalActionConfig;
import mod.azure.atomicdawn.terminal.action.TerminalActionRegistry;

public record TerminalDefinition(
    int schemaVersion,
    Optional<TerminalText> title,
    Optional<TerminalText> header,
    int securityLevel,
    boolean sharedUnlock,
    boolean sharedLockout,
    Optional<Integer> attempts,
    Optional<Integer> lockoutSeconds,
    String startPage,
    Map<String, TerminalPage> pages,
    Map<String, TerminalActionConfig> actions,
    Map<String, BlockPos> targets
) {

    public static final int SCHEMA_VERSION = 1;

    public static final TerminalText DEFAULT_HEADER = TerminalText.key("terminal.atomicdawn.header");

    public static final Codec<TerminalDefinition> CODEC = RecordCodecBuilder.create(
        instance -> instance.group(
            Codec.INT.optionalFieldOf("schema_version", SCHEMA_VERSION).forGetter(TerminalDefinition::schemaVersion),
            TerminalText.optionalField("title").forGetter(TerminalDefinition::title),
            TerminalText.optionalField("header").forGetter(TerminalDefinition::header),
            Codec.INT.optionalFieldOf("security_level", 0).forGetter(TerminalDefinition::securityLevel),
            Codec.BOOL.optionalFieldOf("shared_unlock", false).forGetter(TerminalDefinition::sharedUnlock),
            Codec.BOOL.optionalFieldOf("shared_lockout", false).forGetter(TerminalDefinition::sharedLockout),
            Codec.INT.optionalFieldOf("attempts").forGetter(TerminalDefinition::attempts),
            Codec.INT.optionalFieldOf("lockout_seconds").forGetter(TerminalDefinition::lockoutSeconds),
            Codec.STRING.optionalFieldOf("start_page", "main").forGetter(TerminalDefinition::startPage),
            Codec.unboundedMap(Codec.STRING, TerminalPage.CODEC).fieldOf("pages").forGetter(TerminalDefinition::pages),
            Codec.unboundedMap(Codec.STRING, TerminalActionRegistry.CODEC)
                .optionalFieldOf("actions", Map.of())
                .forGetter(TerminalDefinition::actions),
            Codec.unboundedMap(Codec.STRING, BlockPos.CODEC)
                .optionalFieldOf("targets", Map.of())
                .forGetter(TerminalDefinition::targets)
        ).apply(instance, TerminalDefinition::new)
    );

    public TerminalDefinition {
        pages = Map.copyOf(pages);
        actions = Map.copyOf(actions);
        targets = Map.copyOf(targets);
    }

    public TerminalText titleOrDefault() {
        return title.orElseGet(() -> TerminalText.key("block.atomicdawn.terminal"));
    }

    public TerminalText headerOrDefault() {
        return header.orElse(DEFAULT_HEADER);
    }

    public Optional<TerminalPage> page(String id) {
        return Optional.ofNullable(pages.get(id));
    }

    public Optional<TerminalActionConfig> action(String id) {
        return Optional.ofNullable(actions.get(id));
    }
}
