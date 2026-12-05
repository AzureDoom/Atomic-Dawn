package mod.azure.atomicdawn.terminal.definition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;
import java.util.Optional;

public record TerminalPage(
    Optional<TerminalText> title,
    List<TerminalText> body,
    List<TerminalEntry> entries
) {

    public static final Codec<TerminalPage> CODEC = RecordCodecBuilder.create(
        instance -> instance.group(
            TerminalText.optionalField("title").forGetter(TerminalPage::title),
            TerminalText.listField("body").forGetter(TerminalPage::body),
            TerminalEntry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(TerminalPage::entries)
        ).apply(instance, TerminalPage::new)
    );

    public TerminalPage {
        body = List.copyOf(body);
        entries = List.copyOf(entries);
    }

    public TerminalText titleOr(String fallback) {
        return title.orElseGet(() -> TerminalText.literal(fallback));
    }
}
