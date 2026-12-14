package net.vansencool.lsyaml.parser.validate;

import org.jetbrains.annotations.NotNull;

import java.util.Arrays;

/**
 * Stack of open block indentation levels.
 */
public final class IndentStack {

    private int @NotNull [] levels = new int[32];
    private int depth;

    /**
     * Clears the stack down to the root level.
     */
    public void reset() {
        depth = 0;
        levels[0] = 0;
    }

    /**
     * Returns the innermost open level.
     */
    public int top() {
        return levels[depth];
    }

    /**
     * Opens a level.
     */
    public void push(int indent) {
        if (depth + 1 == levels.length) {
            levels = Arrays.copyOf(levels, levels.length << 1);
        }
        levels[++depth] = indent;
    }

    /**
     * Opens a deeper level or closes the levels deeper than an indentation.
     */
    public void pushOrPop(int indent) {
        if (indent > levels[depth]) {
            push(indent);
            return;
        }
        while (depth > 0 && indent < levels[depth]) {
            depth--;
        }
    }

    /**
     * Returns the deepest open level at or above an indentation.
     */
    public int aligned(int indent) {
        int level = 0;
        for (int i = 0; i <= depth; i++) {
            if (levels[i] <= indent) {
                level = levels[i];
            }
        }
        return level;
    }
}
