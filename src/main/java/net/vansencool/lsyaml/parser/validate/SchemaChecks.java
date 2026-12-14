package net.vansencool.lsyaml.parser.validate;

import org.jetbrains.annotations.NotNull;

/**
 * YAML 1.1 scalar forms the YAML 1.2 core schema reads differently.
 */
public final class SchemaChecks {

    private SchemaChecks() {
    }

    /**
     * Returns whether a span is a YAML 1.1 boolean word.
     */
    public static boolean legacyBoolean(char @NotNull [] chars, int from, int to) {
        int len = to - from;
        if (len == 2) {
            char a = lower(chars[from]);
            char b = lower(chars[from + 1]);
            return (a == 'n' && b == 'o') || (a == 'o' && b == 'n');
        }
        if (len == 3) {
            char a = lower(chars[from]);
            char b = lower(chars[from + 1]);
            char c = lower(chars[from + 2]);
            return (a == 'y' && b == 'e' && c == 's') || (a == 'o' && b == 'f' && c == 'f');
        }
        return false;
    }

    /**
     * Returns whether a span is a YAML 1.1 octal number with a bare leading zero.
     */
    public static boolean legacyOctal(char @NotNull [] chars, int from, int to) {
        if (to - from < 2 || chars[from] != '0') {
            return false;
        }
        for (int i = from + 1; i < to; i++) {
            char c = chars[i];
            if (c < '0' || c > '7') {
                return false;
            }
        }
        return true;
    }

    private static char lower(char c) {
        return c >= 'A' && c <= 'Z' ? (char) (c + 32) : c;
    }
}
