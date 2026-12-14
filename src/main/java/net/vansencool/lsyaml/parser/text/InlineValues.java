package net.vansencool.lsyaml.parser.text;

import org.jetbrains.annotations.NotNull;

/**
 * Tracker of the inline value the last block entry line left behind.
 */
public final class InlineValues {

    /**
     * Line kind of an ordinary line.
     */
    public static final int LINE = 0;

    /**
     * Line kind of a plain scalar continuation line.
     */
    public static final int CONTINUATION = 1;

    /**
     * Line kind of an entry nested under a key that already holds a value.
     */
    public static final int NESTED = 2;

    private int valueColumn = -1;
    private boolean plainOpen;
    private int blockColumn = -1;

    /**
     * Clears all tracked state.
     */
    public void reset() {
        valueColumn = -1;
        plainOpen = false;
        blockColumn = -1;
    }

    /**
     * Ends any open plain scalar at a comment line.
     */
    public void comment() {
        plainOpen = false;
    }

    /**
     * Returns the kind of a non blank, non comment line and records it.
     */
    public int line(char @NotNull [] chars, int indent, int start, int end) {
        if (blockColumn >= 0) {
            if (indent > blockColumn) {
                return LINE;
            }
            blockColumn = -1;
        }
        if (valueColumn >= 0 && indent > valueColumn) {
            if (plainOpen) {
                int textEnd = PlainText.textEnd(chars, start, end);
                if (textEnd != Scan.NONE) {
                    plainOpen = textEnd == end;
                    return CONTINUATION;
                }
            }
            int keyStart = PlainText.afterIndicators(chars, start, end);
            if (keyStart > start || PlainText.indicator(chars, keyStart, end) != Scan.NONE) {
                valueColumn = -1;
                plainOpen = false;
                return NESTED;
            }
            return LINE;
        }
        record(chars, indent, start, end);
        return LINE;
    }

    private void record(char @NotNull [] chars, int indent, int start, int end) {
        valueColumn = -1;
        plainOpen = false;
        int keyStart = PlainText.afterIndicators(chars, start, end);
        if (keyStart == end) {
            return;
        }
        int colon = PlainText.indicator(chars, keyStart, end);
        int value;
        int column;
        if (colon != Scan.NONE) {
            value = colon + 1;
            while (value < end && PlainText.blank(chars[value])) {
                value++;
            }
            if (value == end) {
                return;
            }
            column = indent + keyStart - start;
        } else if (keyStart > start) {
            value = keyStart;
            int marker = keyStart - 1;
            while (PlainText.blank(chars[marker])) {
                marker--;
            }
            column = indent + marker - start;
        } else {
            return;
        }
        char first = chars[value];
        if (first == '|' || first == '>') {
            blockColumn = column;
        } else if (first == '[' || first == '{') {
            if (flowCloses(chars, value, end)) {
                valueColumn = column;
            }
        } else if (first == '\'' || first == '"') {
            if (quoteCloses(chars, value, end)) {
                valueColumn = column;
            }
        } else if (first == '*') {
            valueColumn = column;
        } else if (PlainText.starts(first)) {
            valueColumn = column;
            plainOpen = PlainText.textEnd(chars, value, end) == end;
        }
    }

    private static boolean flowCloses(char @NotNull [] chars, int start, int end) {
        int depth = 0;
        boolean single = false;
        boolean dbl = false;
        for (int i = start; i < end; i++) {
            char c = chars[i];
            if (c == '\'' && !dbl) {
                single = !single;
            } else if (c == '"' && !single) {
                dbl = !dbl;
            } else if (!single && !dbl) {
                if (c == '[' || c == '{') {
                    depth++;
                } else if (c == ']' || c == '}') {
                    depth--;
                }
            }
        }
        return depth <= 0;
    }

    private static boolean quoteCloses(char @NotNull [] chars, int start, int end) {
        char quote = chars[start];
        boolean open = true;
        for (int i = start + 1; i < end; i++) {
            char c = chars[i];
            if (quote == '"' && c == '\\') {
                i++;
            } else if (c == quote) {
                open = !open;
            }
        }
        return !open;
    }
}
