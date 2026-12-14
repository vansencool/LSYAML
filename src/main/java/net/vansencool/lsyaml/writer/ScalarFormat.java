package net.vansencool.lsyaml.writer;

import net.vansencool.lsyaml.metadata.ScalarStyle;
import net.vansencool.lsyaml.node.PlainLines;
import net.vansencool.lsyaml.node.ScalarNode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * YAML text of scalar values and mapping keys.
 */
public final class ScalarFormat {

    private ScalarFormat() {
    }

    /**
     * Returns a scalar with its tag, anchor or alias, laid out at a block indentation or inline when the indentation is null.
     */
    public static @NotNull String scalar(@NotNull ScalarNode scalar, @Nullable String pad, @NotNull WriteOptions options) {
        if (scalar.getMetadata().isAlias()) {
            return "*" + scalar.getMetadata().getAlias();
        }
        StringBuilder sb = new StringBuilder();
        if (scalar.getMetadata().hasAnchor()) {
            sb.append('&').append(scalar.getMetadata().getAnchor()).append(' ');
        }
        if (scalar.getTag() != null) {
            sb.append(scalar.getTag()).append(' ');
        }
        return sb.append(value(scalar, pad, options)).toString();
    }

    /**
     * Returns a mapping key in its quote style, quoted when a plain key would not reparse.
     */
    public static @NotNull String key(@NotNull String key, @NotNull ScalarStyle style, @NotNull WriteOptions options) {
        if (options.quoteStyles() && style == ScalarStyle.SINGLE_QUOTED) {
            return "'" + key.replace("'", "''") + "'";
        }
        if (options.quoteStyles() && style == ScalarStyle.DOUBLE_QUOTED || needsQuoting(key)) {
            return "\"" + escape(key) + "\"";
        }
        return key;
    }

    private static @NotNull String value(@NotNull ScalarNode scalar, @Nullable String pad, @NotNull WriteOptions options) {
        Object value = scalar.getValue();
        if (value == null) {
            return "null";
        }
        String text = value.toString();
        ScalarStyle style = options.quoteStyles() ? scalar.getStyle() : ScalarStyle.PLAIN;
        String blockPad = pad != null ? pad : " ".repeat(options.indent());
        return switch (style) {
            case SINGLE_QUOTED -> "'" + text.replace("'", "''") + "'";
            case DOUBLE_QUOTED -> "\"" + escape(text) + "\"";
            case LITERAL -> block('|', text, blockPad);
            case FOLDED -> block('>', text, blockPad);
            case PLAIN -> plain(scalar, text, pad);
        };
    }

    private static @NotNull String plain(@NotNull ScalarNode scalar, @NotNull String text, @Nullable String pad) {
        List<String> lines = scalar.lines();
        if (pad != null && lines != null && scalar.getStyle() == ScalarStyle.PLAIN) {
            return PlainLines.render(lines, pad);
        }
        if (text.indexOf('\n') >= 0) {
            return "\"" + escape(text) + "\"";
        }
        return text;
    }

    private static @NotNull String block(char indicator, @NotNull String text, @NotNull String pad) {
        StringBuilder sb = new StringBuilder().append(indicator).append('\n');
        for (String line : text.split("\n", -1)) {
            sb.append(pad).append(line).append('\n');
        }
        return sb.toString().stripTrailing();
    }

    private static @NotNull String escape(@NotNull String text) {
        return text.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private static boolean needsQuoting(@NotNull String text) {
        if (text.isEmpty()) return true;
        if (text.contains(": ") || text.contains(" #") || text.contains("\n")) return true;
        if (text.startsWith("&") || text.startsWith("*") || text.startsWith("!")) return true;
        if (text.startsWith("-") || text.startsWith("[") || text.startsWith("{")) return true;
        if (text.startsWith("'") || text.startsWith("\"")) return true;
        if ("true".equalsIgnoreCase(text) || "false".equalsIgnoreCase(text)) return true;
        if ("null".equalsIgnoreCase(text) || "~".equals(text)) return true;
        if ("yes".equalsIgnoreCase(text) || "no".equalsIgnoreCase(text)) return true;
        if ("on".equalsIgnoreCase(text) || "off".equalsIgnoreCase(text)) return true;
        try {
            Double.parseDouble(text);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
