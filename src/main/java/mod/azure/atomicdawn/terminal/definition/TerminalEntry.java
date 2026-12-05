package mod.azure.atomicdawn.terminal.definition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Optional;

public record TerminalEntry(
    TerminalText label,
    Optional<String> target,
    Optional<String> action
) {

    public static final Codec<TerminalEntry> CODEC = RecordCodecBuilder.create(
        instance -> instance.group(
            TerminalText.optionalField("label").forGetter(entry -> Optional.of(entry.label())),
            Codec.STRING.optionalFieldOf("target").forGetter(TerminalEntry::target),
            Codec.STRING.optionalFieldOf("action").forGetter(TerminalEntry::action)
        )
            .apply(
                instance,
                (label, target, action) -> new TerminalEntry(label.orElse(TerminalText.EMPTY), target, action)
            )
    );

    public boolean navigates() {
        return target.isPresent();
    }

    public boolean runsAction() {
        return action.isPresent();
    }
}
