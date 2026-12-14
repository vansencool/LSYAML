package net.vansencool.lsyaml.parser.validate;

import net.vansencool.lsyaml.parser.source.LineIndex;
import org.jetbrains.annotations.NotNull;

/**
 * Shape tests on single source lines.
 */
public final class LineShapes {

    private LineShapes() {
    }

    /**
     * Returns whether a line sits inside a block scalar opened on a shallower line.
     */
    public static boolean blockScalarContent(@NotNull LineIndex lines, char @NotNull [] chars, int lineNum, int indent) {
        for (int prev = lineNum - 1; prev >= 0; prev--) {
            char prevFirst = lines.firstChar(prev);
            if (prevFirst == 0 || prevFirst == '#') {
                continue;
            }
            if (lines.indent(prev) >= indent) {
                continue;
            }
            char last = lastChar(lines, chars, prev);
            return last == '|' || last == '>' || last == '+' || last == '-';
        }
        return false;
    }

    /**
     * Returns whether a line follows a line that leaves a flow collection open.
     */
    public static boolean flowContent(@NotNull LineIndex lines, char @NotNull [] chars, int lineNum) {
        for (int prev = lineNum - 1; prev >= 0; prev--) {
            char prevFirst = lines.firstChar(prev);
            if (prevFirst == 0 || prevFirst == '#') {
                continue;
            }
            char last = lastChar(lines, chars, prev);
            return last == '{' || last == '[' || last == ',';
        }
        return false;
    }

    /**
     * Returns whether a line is a lone token that is neither an entry nor a document marker.
     */
    public static boolean standaloneToken(char @NotNull [] chars, char firstChar, int from, int to) {
        if (firstChar == '|' || firstChar == '>' || firstChar == '[' || firstChar == '{'
                || firstChar == '*' || firstChar == '&' || firstChar == '?' || firstChar == ':') {
            return false;
        }
        return !startsWith(chars, from, to, '-') && !startsWith(chars, from, to, '.');
    }

    /**
     * Returns the change in flow nesting depth across a span.
     */
    public static int flowDelta(char @NotNull [] chars, int from, int to) {
        int d = 0;
        for (int i = from; i < to; i++) {
            char c = chars[i];
            if (c == '{' || c == '[') {
                d++;
            } else if (c == '}' || c == ']') {
                d--;
            }
        }
        return d;
    }

    /**
     * Returns the offset of the first tab in the indentation of a span, or minus one.
     */
    public static int tabInIndent(char @NotNull [] chars, int from, int to) {
        for (int i = from; i < to; i++) {
            char c = chars[i];
            if (c == '\t') {
                return i;
            }
            if (c != ' ') {
                return -1;
            }
        }
        return -1;
    }

    /**
     * Returns the end of a span with trailing spaces removed.
     */
    public static int trimEnd(char @NotNull [] chars, int from, int to) {
        int end = to;
        while (end > from && chars[end - 1] == ' ') {
            end--;
        }
        return end;
    }

    private static char lastChar(@NotNull LineIndex lines, char @NotNull [] chars, int line) {
        int start = lines.contentStart(line);
        int end = trimEnd(chars, start, lines.end(line));
        return end > start ? chars[end - 1] : 0;
    }

    private static boolean startsWith(char @NotNull [] chars, int from, int to, char c) {
        return to - from >= 3 && chars[from] == c && chars[from + 1] == c && chars[from + 2] == c;
    }
}
