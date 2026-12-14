package net.vansencool.lsyaml.parser.parse;

import net.vansencool.lsyaml.node.YamlNode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Mapping from flow content offsets to source offsets.
 */
public record Origins(@NotNull Cursor cursor, int @Nullable [] offsets) {

    /**
     * Places a node at the source offset of a flow content offset.
     */
    public void place(@NotNull YamlNode node, int offset) {
        cursor.place(node, offsets != null ? offsets[offset] : offset);
    }
}
