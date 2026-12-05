package mod.azure.atomicdawn.terminal.definition;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import mod.azure.atomicdawn.terminal.hacking.TerminalSecurity;

public final class TerminalDefinitionValidator {

    public static final int MAX_TITLE = 64;

    public static final int MAX_LABEL = 64;

    public static final int MAX_LINE = TerminalText.MAX_LENGTH;

    public static final int MAX_PAGES = 64;

    public static final int MAX_ENTRIES = 24;

    public static final int MAX_BODY_LINES = 256;

    public static final int MAX_ACTIONS = 64;

    public static final int MAX_TARGETS = 64;

    public static final int MAX_TARGET_OFFSET = 64;

    private static final Pattern ID = Pattern.compile("[a-z0-9_./-]{1,32}");

    private static final Set<String> ROOT_KEYS = Set.of(
        "schema_version",
        "title",
        "title_key",
        "header",
        "header_key",
        "security_level",
        "shared_unlock",
        "shared_lockout",
        "attempts",
        "lockout_seconds",
        "start_page",
        "pages",
        "actions",
        "targets"
    );

    private static final Set<String> PAGE_KEYS = Set.of("title", "title_key", "body", "body_keys", "entries");

    private static final Set<String> ENTRY_KEYS = Set.of("label", "label_key", "target", "action");

    private TerminalDefinitionValidator() {}

    public static List<String> unknownFields(JsonElement json) {
        var warnings = new ArrayList<String>();
        if (!(json instanceof JsonObject root)) {
            return warnings;
        }
        unknown(root, ROOT_KEYS, "", warnings::add);
        if (root.get("pages") instanceof JsonObject pages) {
            for (var page : pages.entrySet()) {
                if (!(page.getValue() instanceof JsonObject pageObject)) {
                    continue;
                }
                var path = "pages." + page.getKey();
                unknown(pageObject, PAGE_KEYS, path, warnings::add);
                if (pageObject.has("entries") && pageObject.get("entries").isJsonArray()) {
                    var entries = pageObject.getAsJsonArray("entries");
                    for (var i = 0; i < entries.size(); i++) {
                        if (entries.get(i) instanceof JsonObject entry) {
                            unknown(entry, ENTRY_KEYS, path + ".entries[" + i + "]", warnings::add);
                        }
                    }
                }
            }
        }
        return warnings;
    }

    private static void unknown(JsonObject object, Set<String> known, String path, Consumer<String> warnings) {
        for (var key : object.keySet()) {
            if (!known.contains(key)) {
                warnings.accept("unknown field '" + (path.isEmpty() ? key : path + "." + key) + "'");
            }
        }
    }

    public static List<String> validate(TerminalDefinition definition) {
        var errors = new ArrayList<String>();
        if (definition.schemaVersion() != TerminalDefinition.SCHEMA_VERSION) {
            errors.add("unsupported schema_version " + definition.schemaVersion());
        }
        if (
            definition.securityLevel() < TerminalSecurity.MIN_LEVEL
                || definition.securityLevel() > TerminalSecurity.MAX_LEVEL
        ) {
            errors.add(
                "security_level must be between " + TerminalSecurity.MIN_LEVEL + " and " + TerminalSecurity.MAX_LEVEL
            );
        }
        definition.attempts()
            .filter(value -> value < 1 || value > 10)
            .ifPresent(value -> errors.add("attempts must be 1-10"));
        definition.lockoutSeconds()
            .filter(value -> value < 0 || value > 3600)
            .ifPresent(value -> errors.add("lockout_seconds must be 0-3600"));
        definition.title().ifPresent(title -> text(title, MAX_TITLE, "title", errors));
        definition.header().ifPresent(header -> text(header, MAX_LINE, "header", errors));
        if (definition.pages().isEmpty()) {
            errors.add("at least one page is required");
        }
        if (definition.pages().size() > MAX_PAGES) {
            errors.add("too many pages (max " + MAX_PAGES + ")");
        }
        if (!definition.pages().containsKey(definition.startPage())) {
            errors.add("start_page '" + definition.startPage() + "' is not defined");
        }
        if (definition.actions().size() > MAX_ACTIONS) {
            errors.add("too many actions (max " + MAX_ACTIONS + ")");
        }
        if (definition.targets().size() > MAX_TARGETS) {
            errors.add("too many targets (max " + MAX_TARGETS + ")");
        }
        for (var page : definition.pages().entrySet()) {
            validatePage(definition, page.getKey(), page.getValue(), errors);
        }
        for (var action : definition.actions().entrySet()) {
            if (!ID.matcher(action.getKey()).matches()) {
                errors.add("invalid action id '" + action.getKey() + "'");
            }
            action.getValue().validate(message -> errors.add("action '" + action.getKey() + "': " + message));
        }
        for (var target : definition.targets().entrySet()) {
            if (!ID.matcher(target.getKey()).matches()) {
                errors.add("invalid target id '" + target.getKey() + "'");
            }
            var offset = target.getValue();
            if (
                Math.abs(offset.getX()) > MAX_TARGET_OFFSET || Math.abs(offset.getY()) > MAX_TARGET_OFFSET
                    || Math.abs(offset.getZ()) > MAX_TARGET_OFFSET
            ) {
                errors.add("target '" + target.getKey() + "' offset exceeds " + MAX_TARGET_OFFSET + " blocks");
            }
        }
        return errors;
    }

    private static void validatePage(TerminalDefinition definition, String id, TerminalPage page, List<String> errors) {
        var path = "page '" + id + "'";
        if (!ID.matcher(id).matches()) {
            errors.add("invalid page id '" + id + "'");
        }
        page.title().ifPresent(title -> text(title, MAX_TITLE, path + " title", errors));
        if (page.body().size() > MAX_BODY_LINES) {
            errors.add(path + " has too many body lines (max " + MAX_BODY_LINES + ")");
        }
        for (var line : page.body()) {
            text(line, MAX_LINE, path + " body line", errors);
        }
        if (page.entries().size() > MAX_ENTRIES) {
            errors.add(path + " has too many entries (max " + MAX_ENTRIES + ")");
        }
        if (page.body().isEmpty() && page.entries().isEmpty()) {
            errors.add(path + " has no body or entries");
        }
        for (var i = 0; i < page.entries().size(); i++) {
            var entry = page.entries().get(i);
            var entryPath = path + " entry " + i;
            if (entry.label().isEmpty()) {
                errors.add(entryPath + " is missing a label");
            } else {
                text(entry.label(), MAX_LABEL, entryPath + " label", errors);
            }
            if (entry.navigates() == entry.runsAction()) {
                errors.add(entryPath + " must define exactly one of 'target' or 'action'");
            }
            entry.target()
                .filter(target -> !definition.pages().containsKey(target))
                .ifPresent(target -> errors.add(entryPath + " targets undefined page '" + target + "'"));
            entry.action()
                .filter(action -> !definition.actions().containsKey(action))
                .ifPresent(action -> errors.add(entryPath + " references undefined action '" + action + "'"));
        }
    }

    private static void text(TerminalText text, int max, String path, List<String> errors) {
        if (text.value().length() > max) {
            errors.add(path + " exceeds " + max + " characters");
        }
    }
}
