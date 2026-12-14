package net.vansencool.lsyaml.parser.text;

import org.jetbrains.annotations.NotNull;

/**
 * Rules of plain scalar text in block context.
 */
public final class PlainText {

    private PlainText() {
    }

    /**
     * Returns whether a character can start a plain scalar that continues on deeper lines.
     */
    public static boolean starts(char c) {
        return switch (c) {
            case '\'', '"', '|', '>', '[', '{', '*', '&', '!', '%', '@', '`', '#' -> false;
            default -> true;
        };
    }

    /**
     * Returns the end of the plain text in a span, or {@link Scan#NONE} when the span holds a mapping indicator.
     */
    public static int textEnd(char @NotNull [] chars, int start, int end) {
        for (int i = start; i < end; i++) {
            char c = chars[i];
            if (c == ':' && (i + 1 == end || blank(chars[i + 1]))) {
                return Scan.NONE;
            }
            if (c == '#' && i > start && blank(chars[i - 1])) {
                int textEnd = i;
                while (textEnd > start && blank(chars[textEnd - 1])) {
                    textEnd--;
                }
                return textEnd;
            }
        }
        return end;
    }

    /**
     * Returns the offset past any leading block indicators of a line.
     */
    public static int afterIndicators(char @NotNull [] chars, int start, int end) {
        int i = start;
        while (i < end && (chars[i] == '-' || chars[i] == '?' || chars[i] == ':') && (i + 1 == end || blank(chars[i + 1]))) {
            i++;
            while (i < end && blank(chars[i])) {
                i++;
            }
        }
        return i;
    }

    /**
     * Returns the offset of the mapping indicator of a line from a key start, or {@link Scan#NONE}.
     */
    public static int indicator(char @NotNull [] chars, int start, int end) {
        int i = start;
        if (i < end && (chars[i] == '\'' || chars[i] == '"')) {
            char quote = chars[i];
            i++;
            while (i < end && chars[i] != quote) {
                i++;
            }
        }
        for (; i < end; i++) {
            char c = chars[i];
            if (c == ':' && (i + 1 == end || blank(chars[i + 1]))) {
                return i;
            }
            if (c == '#' && i > start && blank(chars[i - 1])) {
                return Scan.NONE;
            }
        }
        return Scan.NONE;
    }

    /**
     * Returns whether a span starts with a sequence entry dash, one followed by a space, a tab or its end.
     */
    public static boolean sequenceDash(char @NotNull [] chars, int start, int end) {
        return start < end && chars[start] == '-' && (start + 1 == end || blank(chars[start + 1]));
    }

    /**
     * Returns whether a character is a space or tab.
     */
    public static boolean blank(char c) {
        return c == ' ' || c == '\t';
    }
}
