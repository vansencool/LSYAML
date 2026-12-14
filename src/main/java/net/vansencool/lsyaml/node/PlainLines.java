package net.vansencool.lsyaml.node;

import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Source line split of a multi line plain scalar, with empty strings for blank lines.
 */
public final class PlainLines {

    private PlainLines() {
    }

    /**
     * Returns the value a list of plain scalar lines folds to.
     */
    public static @NotNull String fold(@NotNull List<String> lines) {
        StringBuilder sb = new StringBuilder(lines.get(0));
        int breaks = 0;
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isEmpty()) {
                breaks++;
                continue;
            }
            if (breaks == 0) {
                sb.append(' ');
            } else {
                sb.append("\n".repeat(breaks));
            }
            breaks = 0;
            sb.append(line);
        }
        return sb.toString();
    }

    /**
     * Returns plain scalar lines joined with each continuation line behind an indentation.
     */
    public static @NotNull String render(@NotNull List<String> lines, @NotNull String pad) {
        StringBuilder sb = new StringBuilder(lines.get(0));
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            sb.append('\n');
            if (!line.isEmpty()) {
                sb.append(pad).append(line);
            }
        }
        return sb.toString();
    }
}
