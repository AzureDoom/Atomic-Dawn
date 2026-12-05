package mod.azure.atomicdawn.terminal.definition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public record TerminalText(
    String value,
    boolean translate
) {

    public static final int MAX_LENGTH = 256;

    public static final TerminalText EMPTY = new TerminalText("", false);

    public static final StreamCodec<ByteBuf, TerminalText> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.stringUtf8(MAX_LENGTH),
        TerminalText::value,
        ByteBufCodecs.BOOL,
        TerminalText::translate,
        TerminalText::new
    );

    public static TerminalText literal(String value) {
        return new TerminalText(value, false);
    }

    public static TerminalText key(String key) {
        return new TerminalText(key, true);
    }

    public static MapCodec<Optional<TerminalText>> optionalField(String name) {
        return RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                Codec.STRING.optionalFieldOf(name)
                    .forGetter(text -> text.filter(value -> !value.translate()).map(TerminalText::value)),
                Codec.STRING.optionalFieldOf(name + "_key")
                    .forGetter(text -> text.filter(TerminalText::translate).map(TerminalText::value))
            ).apply(instance, (literal, key) -> key.map(TerminalText::key).or(() -> literal.map(TerminalText::literal)))
        );
    }

    public static MapCodec<List<TerminalText>> listField(String name) {
        return RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                Codec.STRING.listOf()
                    .optionalFieldOf(name, List.of())
                    .forGetter(
                        lines -> lines.stream().filter(line -> !line.translate()).map(TerminalText::value).toList()
                    ),
                Codec.STRING.listOf()
                    .optionalFieldOf(name + "_keys", List.of())
                    .forGetter(
                        lines -> lines.stream().filter(TerminalText::translate).map(TerminalText::value).toList()
                    )
            ).apply(instance, TerminalText::combine)
        );
    }

    private static List<TerminalText> combine(List<String> literals, List<String> keys) {
        var lines = new ArrayList<TerminalText>(literals.size() + keys.size());
        literals.forEach(line -> lines.add(literal(line)));
        keys.forEach(line -> lines.add(key(line)));
        return List.copyOf(lines);
    }

    public boolean isEmpty() {
        return value.isBlank();
    }

    public Component component() {
        return translate ? Component.translatable(value) : Component.literal(value);
    }
}
