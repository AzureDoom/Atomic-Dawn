package mod.azure.atomicdawn.client.effect;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

final class IrisPackLightAdapter {

    private static final Pattern DECLARATION = Pattern.compile(
        "\\bvec3\\s+((?i:(?:block|torch|artificial)_?light(?:ing|_?col(?:or|our)?|_?contribution)?))\\s*=\\s*([^;]*);"
    );

    private static final Pattern LIGHTMAP_HINT = Pattern.compile("(?i)light_?map|lmcoord|torch");

    private static final Pattern FUNCTION = Pattern.compile(
        "\\b\\w+\\s+(\\w+)\\s*\\(([^(){};]*)\\)\\s*\\{"
    );

    private static final Pattern VIEW_INVERSE = Pattern.compile("\\bgbufferModelViewInverse\\b");

    private static final Set<String> KEYWORDS = Set.of("if", "for", "while", "switch", "return", "else");

    private static final String[] PLAYER_POSITIONS = {
        "playerPos",
        "feetPlayerPos",
        "eyePlayerPos",
        "scenePos",
        "scene_pos",
        "playerPosition" };

    private static final String HELPER = """
        vec3 ad_iris_colorize(vec3 light, vec3 base, vec3 rgb) {
            float peak = max(rgb.r, max(rgb.g, rgb.b));
            if (peak <= 0.0001) return light;
            const vec3 luma = vec3(0.2126, 0.7152, 0.0722);
            float weight = clamp(peak * 2.0, 0.0, 1.0);
            float current = dot(light, luma);
            float level = max(current, dot(base, luma) * weight);
            vec3 hue = rgb / peak;
            vec3 tinted = hue * level / max(dot(hue, luma), 0.05);
            return mix(light * (level / max(current, 0.00001)), tinted, weight);
        }
        """;

    private record Edit(
        int at,
        int end,
        String text
    ) {}

    private record Function(
        int start,
        int body,
        int end,
        String params
    ) {}

    private IrisPackLightAdapter() {}

    static String patch(String source, String uniforms) {
        var functions = functions(source);
        var edits = new ArrayList<Edit>();
        var declaration = DECLARATION.matcher(source);
        int firstFunction = -1;
        boolean needsViewInverse = false;
        var used = new ArrayList<Function>();
        var viewInverse = VIEW_INVERSE.matcher(source);
        int viewInverseAt = viewInverse.find() ? viewInverse.start() : -1;
        while (declaration.find()) {
            if (!LIGHTMAP_HINT.matcher(declaration.group(2)).find()) {
                continue;
            }
            var function = enclosing(functions, declaration.start());
            if (function == null || used.contains(function)) {
                continue;
            }
            var scope = function.params() + "\n" + source.substring(function.body(), declaration.start());
            var position = playerPosition(scope);
            if (position == null) {
                var view = typed(scope, "viewPos");
                if (view == null || (viewInverseAt >= 0 && viewInverseAt > function.start())) {
                    continue;
                }
                needsViewInverse |= viewInverseAt < 0;
                position = "(gbufferModelViewInverse * vec4(" + view + ", 1.0)).xyz";
            }
            var name = declaration.group(1);
            used.add(function);
            firstFunction = firstFunction < 0 ? function.start() : Math.min(firstFunction, function.start());
            edits.add(
                new Edit(
                    declaration.end(),
                    declaration.end(),
                    "\n    vec3 adDynRgb = ad_iris_rgb(" + position + ");\n    vec3 adDynBase = " + name
                        + ";\n    " + name + " = ad_iris_colorize(" + name + ", adDynBase, adDynRgb);\n"
                )
            );
            edits.addAll(assignments(source, name, declaration.end(), function.end()));
        }
        if (edits.isEmpty()) {
            return source;
        }
        edits.sort((a, b) -> Integer.compare(b.at(), a.at()));
        var output = new StringBuilder(source);
        for (var edit : edits) {
            output.replace(edit.at(), edit.end(), edit.text());
        }
        var header = (needsViewInverse ? "uniform mat4 gbufferModelViewInverse;\n" : "") + uniforms + "\n" + HELPER
            + "\n";
        output.insert(firstFunction, header);
        return output.toString();
    }

    private static List<Function> functions(String source) {
        var result = new ArrayList<Function>();
        var matcher = FUNCTION.matcher(source);
        while (matcher.find()) {
            var type = source.substring(matcher.start(), matcher.start(1)).trim();
            if (KEYWORDS.contains(matcher.group(1)) || KEYWORDS.contains(type)) {
                continue;
            }
            int end = functionEnd(source, matcher.end());
            if (end > 0) {
                result.add(new Function(matcher.start(), matcher.end(), end, matcher.group(2)));
            }
        }
        return result;
    }

    private static Function enclosing(List<Function> functions, int at) {
        Function result = null;
        for (var function : functions) {
            if (function.body() <= at && at < function.end()) {
                result = function;
            }
        }
        return result;
    }

    private static String playerPosition(String scope) {
        for (var name : PLAYER_POSITIONS) {
            var typed = typed(scope, name);
            if (typed != null) {
                return typed;
            }
        }
        return null;
    }

    private static String typed(String scope, String name) {
        var matcher = Pattern.compile("\\b(vec3|vec4)\\s+" + name + "\\b").matcher(scope);
        if (!matcher.find()) {
            return null;
        }
        return matcher.group(1).equals("vec4") ? name + ".xyz" : name;
    }

    private static List<Edit> assignments(String source, String name, int from, int to) {
        var edits = new ArrayList<Edit>();
        var matcher = Pattern.compile("\\b" + name + "\\s*([-+*/]?)=(?!=)[^;{}]*;").matcher(source);
        matcher.region(from, to);
        int depth = 0;
        int scanned = from;
        while (matcher.find()) {
            for (int i = scanned; i < matcher.start(); i++) {
                char c = source.charAt(i);
                if (c == '{') {
                    depth++;
                } else if (c == '}') {
                    depth--;
                }
            }
            scanned = matcher.start();
            if (depth < 0) {
                break;
            }
            var statement = matcher.group();
            if (!balanced(statement) || !statementStart(source, matcher.start())) {
                continue;
            }
            edits.add(
                new Edit(
                    matcher.start(),
                    matcher.end(),
                    "{ " + statement + " " + name + " = ad_iris_colorize(" + name + ", " + (matcher.group(1)
                        .isEmpty() ? "adDynBase" : "vec3(0.0)") + ", adDynRgb); }"
                )
            );
        }
        return edits;
    }

    private static boolean balanced(String statement) {
        int depth = 0;
        for (int i = 0; i < statement.length(); i++) {
            char c = statement.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')' && --depth < 0) {
                return false;
            }
        }
        return depth == 0;
    }

    private static boolean statementStart(String source, int at) {
        int i = at - 1;
        while (i >= 0 && Character.isWhitespace(source.charAt(i))) {
            i--;
        }
        if (i < 0) {
            return true;
        }
        char c = source.charAt(i);
        if (c == ';' || c == '{' || c == '}' || c == ')' || c == ':') {
            return true;
        }
        return i >= 3 && source.startsWith("else", i - 3) && (i < 4 || !Character.isLetterOrDigit(
            source.charAt(i - 4)
        ));
    }

    static int functionEnd(String source, int start) {
        int depth = 1;
        for (int i = start; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}' && --depth == 0) {
                return i;
            }
        }
        return -1;
    }
}
