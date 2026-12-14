package net.vansencool.lsyaml.writer;

import net.vansencool.lsyaml.metadata.CollectionStyle;
import net.vansencool.lsyaml.node.AdjacentLine;
import net.vansencool.lsyaml.node.ListNode;
import net.vansencool.lsyaml.node.MapNode;
import net.vansencool.lsyaml.node.ScalarNode;
import net.vansencool.lsyaml.node.YamlNode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Serializer of YAML node trees.
 */
public final class YamlWriter {

    private final @NotNull WriteOptions options;
    private final @NotNull StringBuilder sb = new StringBuilder();

    private YamlWriter(@NotNull WriteOptions options) {
        this.options = options;
    }

    /**
     * Returns the YAML text of a node.
     */
    public static @NotNull String write(@NotNull YamlNode node, @NotNull WriteOptions options) {
        YamlWriter writer = new YamlWriter(options);
        writer.node(node, 0, true);
        return writer.sb.toString();
    }

    private void node(@NotNull YamlNode node, int level, boolean root) {
        if (node instanceof MapNode map) {
            map(map, level, root, false);
        } else if (node instanceof ListNode list) {
            list(list, level, root, false);
        } else if (node instanceof ScalarNode scalar) {
            sb.append(ScalarFormat.scalar(scalar, pad(level), options));
            comment(scalar.getInlineComment());
        }
    }

    private void map(@NotNull MapNode map, int level, boolean root, boolean compact) {
        String indent = pad(level);
        leading(map.getLeadingLines(), indent, root);
        if (map.getStyle() == CollectionStyle.FLOW) {
            anchor(map, true);
            flowMap(map, level);
            comment(map.getInlineComment());
            trailing(map, indent);
            return;
        }
        boolean anchored = anchor(map, false);
        boolean first = true;
        for (MapNode.MapEntry entry : map.entries()) {
            boolean inline = first && compact;
            if (!inline && (!first || !root || anchored)) {
                sb.append('\n');
            }
            first = false;
            if (!inline) {
                lines(entry.getLeadingLines(), indent);
                sb.append(indent);
            }
            if (entry.hasComplexKey()) {
                sb.append("? ");
                //noinspection DataFlowIssue
                node(entry.getComplexKey(), level + 1, false);
                sb.append('\n').append(indent).append(':');
            } else {
                sb.append(ScalarFormat.key(entry.getKey(), entry.getKeyStyle(), options, false)).append(':');
            }
            value(entry.getValue(), entry.getInlineComment(), level);
        }
        trailing(map, indent);
    }

    private void list(@NotNull ListNode list, int level, boolean root, boolean compact) {
        String indent = pad(level);
        leading(list.getLeadingLines(), indent, root);
        if (list.getStyle() == CollectionStyle.FLOW) {
            anchor(list, true);
            flowList(list, level);
            comment(list.getInlineComment());
            trailing(list, indent);
            return;
        }
        boolean anchored = anchor(list, false);
        boolean first = true;
        for (ListNode.ListEntry entry : list.entries()) {
            boolean inline = first && compact;
            if (!inline && (!first || !root || anchored)) {
                sb.append('\n');
            }
            first = false;
            if (!inline) {
                lines(entry.getLeadingLines(), indent);
                sb.append(indent);
            }
            sb.append('-');
            YamlNode value = entry.getValue();
            if (compactable(value, entry.getInlineComment())) {
                sb.append(" ".repeat(options.indent() - 1));
                if (value instanceof MapNode map) {
                    map(map, level + 1, false, true);
                } else {
                    list((ListNode) value, level + 1, false, true);
                }
            } else {
                value(value, entry.getInlineComment(), level);
            }
        }
        trailing(list, indent);
    }

    private boolean compactable(@NotNull YamlNode value, @Nullable String comment) {
        if (options.indent() < 2 || comment != null || flow(value) || emptyBlock(value) != null) {
            return false;
        }
        if (value.getMetadata().hasAnchor() || !value.getLeadingLines().isEmpty()) {
            return false;
        }
        if (value instanceof MapNode map) {
            MapNode.MapEntry first = map.entries().iterator().next();
            return first.getLeadingLines().isEmpty() && !first.hasComplexKey();
        }
        return value instanceof ListNode list && list.entries().iterator().next().getLeadingLines().isEmpty();
    }

    private void value(@NotNull YamlNode value, @Nullable String comment, int level) {
        String empty = emptyBlock(value);
        if (empty != null) {
            anchor(value, false);
            sb.append(' ').append(empty);
            comment(comment);
        } else if (flow(value)) {
            sb.append(' ');
            if (comment != null && options.comments()) {
                sb.append('#').append(comment).append('\n').append(pad(level));
            }
            node(value, level + 1, false);
        } else if (value instanceof MapNode || value instanceof ListNode) {
            comment(comment);
            node(value, level + 1, false);
        } else {
            sb.append(' ');
            node(value, level + 1, false);
            comment(comment);
        }
    }

    private void flowMap(@NotNull MapNode map, int level) {
        if (map.isMultiLineFlow()) {
            String entryPad = pad(Math.max(0, level - 1) + 1);
            sb.append("{\n");
            boolean first = true;
            for (MapNode.MapEntry entry : map.entries()) {
                sb.append(first ? "" : ",\n").append(entryPad).append(ScalarFormat.key(entry.getKey(), entry.getKeyStyle(), options, true)).append(": ");
                first = false;
                flowValue(entry.getValue(), level + 1);
            }
            sb.append('\n').append(pad(Math.max(0, level - 1))).append('}');
            return;
        }
        sb.append('{');
        boolean first = true;
        for (MapNode.MapEntry entry : map.entries()) {
            sb.append(first ? "" : ", ").append(ScalarFormat.key(entry.getKey(), entry.getKeyStyle(), options, true)).append(": ");
            first = false;
            flowValue(entry.getValue(), level + 1);
        }
        sb.append('}');
    }

    private void flowList(@NotNull ListNode list, int level) {
        if (list.isMultiLineFlow()) {
            String entryPad = pad(Math.max(0, level - 1) + 1);
            sb.append("[\n");
            boolean first = true;
            for (ListNode.ListEntry entry : list.entries()) {
                sb.append(first ? "" : ",\n").append(entryPad);
                first = false;
                flowValue(entry.getValue(), level + 1);
            }
            sb.append('\n').append(pad(Math.max(0, level - 1))).append(']');
            return;
        }
        sb.append('[');
        boolean first = true;
        for (ListNode.ListEntry entry : list.entries()) {
            sb.append(first ? "" : ", ");
            first = false;
            flowValue(entry.getValue(), level + 1);
        }
        sb.append(']');
    }

    private void flowValue(@NotNull YamlNode node, int level) {
        if (node instanceof MapNode map) {
            anchor(map, true);
            flowMap(map, level);
        } else if (node instanceof ListNode list) {
            anchor(list, true);
            flowList(list, level);
        } else if (node instanceof ScalarNode scalar) {
            sb.append(ScalarFormat.scalar(scalar, null, options));
        }
    }

    private boolean anchor(@NotNull YamlNode node, boolean flow) {
        if (!node.getMetadata().hasAnchor()) {
            return false;
        }
        if (flow) {
            sb.append('&').append(node.getMetadata().getAnchor()).append(' ');
        } else {
            sb.append(sb.isEmpty() ? "&" : " &").append(node.getMetadata().getAnchor());
        }
        return true;
    }

    private void leading(@NotNull List<AdjacentLine> lines, @NotNull String indent, boolean root) {
        for (AdjacentLine line : lines) {
            if (line.isComment()) {
                if (options.comments()) {
                    if (!root || !sb.isEmpty()) {
                        sb.append(indent);
                    }
                    sb.append('#').append(line.content()).append('\n');
                }
            } else if (options.emptyLines() && !root) {
                sb.append('\n');
            }
        }
    }

    private void lines(@NotNull List<AdjacentLine> lines, @NotNull String indent) {
        for (AdjacentLine line : lines) {
            if (line.isComment()) {
                if (options.comments()) {
                    sb.append(indent).append('#').append(line.content()).append('\n');
                }
            } else if (options.emptyLines()) {
                sb.append('\n');
            }
        }
    }

    private void trailing(@NotNull YamlNode node, @NotNull String indent) {
        for (AdjacentLine line : node.getTrailingLines()) {
            if (line.isComment()) {
                if (options.comments()) {
                    sb.append('\n').append(indent).append('#').append(line.content());
                }
            } else if (options.emptyLines()) {
                sb.append('\n');
            }
        }
    }

    private void comment(@Nullable String comment) {
        if (comment != null && options.comments()) {
            sb.append(" #").append(comment);
        }
    }

    private @NotNull String pad(int level) {
        return " ".repeat(options.indent() * level);
    }

    private static boolean flow(@NotNull YamlNode node) {
        return node instanceof MapNode map && map.getStyle() == CollectionStyle.FLOW
                || node instanceof ListNode list && list.getStyle() == CollectionStyle.FLOW;
    }

    private static @Nullable String emptyBlock(@NotNull YamlNode node) {
        if (node instanceof MapNode map && map.isEmpty() && map.getStyle() != CollectionStyle.FLOW) {
            return "{}";
        }
        if (node instanceof ListNode list && list.isEmpty() && list.getStyle() != CollectionStyle.FLOW) {
            return "[]";
        }
        return null;
    }
}
