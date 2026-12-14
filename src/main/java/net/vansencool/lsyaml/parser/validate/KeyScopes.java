package net.vansencool.lsyaml.parser.validate;

import net.vansencool.lsyaml.node.IntHashMap;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;

/**
 * Stack of key sets, one per mapping indentation level.
 */
public final class KeyScopes {

    private int @NotNull [] indents = new int[16];
    private IntHashMap @NotNull [] maps = new IntHashMap[16];
    private int depth;

    /**
     * Clears all scopes.
     */
    public void reset() {
        depth = 0;
    }

    /**
     * Closes the scopes deeper than an indentation.
     */
    public void prune(int indent) {
        while (depth > 0 && indents[depth - 1] > indent) {
            depth--;
        }
    }

    /**
     * Returns the key set of an indentation level, opening it when absent.
     */
    public @NotNull IntHashMap scope(int indent) {
        if (depth > 0 && indents[depth - 1] == indent) {
            return maps[depth - 1];
        }
        if (depth == maps.length) {
            indents = Arrays.copyOf(indents, depth << 1);
            maps = Arrays.copyOf(maps, depth << 1);
        }
        IntHashMap map = maps[depth];
        if (map == null) {
            map = new IntHashMap();
            maps[depth] = map;
        } else {
            map.clear();
        }
        indents[depth] = indent;
        depth++;
        return map;
    }
}
