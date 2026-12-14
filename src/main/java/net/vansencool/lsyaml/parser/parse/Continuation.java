package net.vansencool.lsyaml.parser.parse;

import net.vansencool.lsyaml.metadata.ScalarStyle;
import net.vansencool.lsyaml.node.ScalarNode;
import net.vansencool.lsyaml.node.YamlNode;
import net.vansencool.lsyaml.parser.text.PlainText;
import net.vansencool.lsyaml.parser.text.Scan;
import net.vansencool.lsyaml.parser.text.Slice;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Reader of the continuation lines of a multi line plain scalar.
 */
public final class Continuation {

    private Continuation() {
    }

    /**
     * Extends an inline plain scalar with the deeper continuation lines at the cursor.
     */
    public static void extend(@NotNull Cursor cursor, @NotNull YamlNode node, char first, int parentIndent) {
        if (!(node instanceof ScalarNode scalar) || scalar.getStyle() != ScalarStyle.PLAIN || !PlainText.starts(first)
                || !(scalar.getValue() instanceof String head)) {
            return;
        }
        List<String> lines = null;
        int blanks = 0;
        int resume = cursor.line();
        while (cursor.hasMore()) {
            char lineFirst = cursor.firstChar();
            if (lineFirst == 0) {
                blanks++;
                cursor.advance();
                continue;
            }
            if (lineFirst == '#' || cursor.indent() <= parentIndent) {
                break;
            }
            Slice content = cursor.trimmedContent();
            char[] chars = content.array();
            int start = content.start();
            int textEnd = PlainText.textEnd(chars, start, content.end());
            if (textEnd == Scan.NONE) {
                break;
            }
            if (lines == null) {
                lines = new ArrayList<>();
                lines.add(head);
            }
            for (; blanks > 0; blanks--) {
                lines.add("");
            }
            lines.add(new String(chars, start, textEnd - start));
            cursor.advance();
            resume = cursor.line();
            if (textEnd < content.end()) {
                int hash = textEnd;
                while (chars[hash] != '#') {
                    hash++;
                }
                scalar.setInlineComment(new String(chars, hash + 1, content.end() - hash - 1));
                break;
            }
        }
        cursor.line(resume);
        if (lines != null) {
            scalar.lines(lines);
        }
    }
}
