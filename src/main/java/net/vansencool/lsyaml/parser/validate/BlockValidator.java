package net.vansencool.lsyaml.parser.validate;

import net.vansencool.lsyaml.diagnostic.Diagnostic;
import net.vansencool.lsyaml.node.IntHashMap;
import net.vansencool.lsyaml.parser.YamlValidator;
import net.vansencool.lsyaml.parser.diagnostic.DuplicateAnchorDiagnostic;
import net.vansencool.lsyaml.parser.diagnostic.DuplicateKeyDiagnostic;
import net.vansencool.lsyaml.parser.diagnostic.EmptyKeyDiagnostic;
import net.vansencool.lsyaml.parser.diagnostic.IndentationDiagnostic;
import net.vansencool.lsyaml.parser.diagnostic.InvalidSyntaxDiagnostic;
import net.vansencool.lsyaml.parser.diagnostic.LegacyBooleanDiagnostic;
import net.vansencool.lsyaml.parser.diagnostic.LegacyOctalDiagnostic;
import net.vansencool.lsyaml.parser.diagnostic.NestedValueDiagnostic;
import net.vansencool.lsyaml.parser.diagnostic.TabIndentDiagnostic;
import net.vansencool.lsyaml.parser.diagnostic.UnclosedQuoteDiagnostic;
import net.vansencool.lsyaml.parser.diagnostic.UndefinedAliasDiagnostic;
import net.vansencool.lsyaml.parser.source.LineIndex;
import net.vansencool.lsyaml.parser.source.Source;
import net.vansencool.lsyaml.parser.text.InlineValues;
import net.vansencool.lsyaml.parser.text.PlainText;
import net.vansencool.lsyaml.parser.text.Scan;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Validator that reports YAML 1.2 errors, with optional duplicate key errors and warnings.
 */
public final class BlockValidator implements YamlValidator {

    private final boolean duplicateKeys;
    private final boolean warnings;
    private final @NotNull Map<String, int[]> anchors = new HashMap<>();
    private final @NotNull InlineValues values = new InlineValues();
    private final @NotNull KeyScopes keys = new KeyScopes();
    private final @NotNull IndentStack indents = new IndentStack();
    private LineIndex lines;
    private @Nullable String sourceFile;
    private char @NotNull [] chars = new char[0];
    private @Nullable String fullSource;
    private @NotNull List<Diagnostic> out = List.of();

    private BlockValidator(boolean duplicateKeys, boolean warnings) {
        this.duplicateKeys = duplicateKeys;
        this.warnings = warnings;
    }

    /**
     * Returns a validator with duplicate key errors and warnings each on or off.
     */
    public static @NotNull BlockValidator create(boolean duplicateKeys, boolean warnings) {
        return new BlockValidator(duplicateKeys, warnings);
    }

    @Override
    public void validate(@NotNull Source source, @NotNull LineIndex lines, @Nullable String sourceFile, @NotNull List<Diagnostic> diagnostics) {
        this.lines = lines;
        this.sourceFile = sourceFile;
        this.out = diagnostics;
        this.chars = source.chars();
        this.fullSource = null;
        anchors.clear();
        values.reset();
        keys.reset();
        indents.reset();

        int flowDepth = 0;
        int complexKeyIndent = -1;
        int totalLines = lines.count();

        for (int lineNum = 0; lineNum < totalLines; lineNum++) {
            char firstChar = lines.firstChar(lineNum);
            if (firstChar == 0) {
                continue;
            }
            if (firstChar == '#') {
                values.comment();
                continue;
            }

            int lineStart = lines.start(lineNum);
            int lineEnd = LineShapes.trimEnd(chars, lineStart, lines.end(lineNum));

            int tab = LineShapes.tabInIndent(chars, lineStart, lineEnd);
            if (tab >= 0) {
                int tabEnd = tab;
                while (tabEnd < lineEnd && chars[tabEnd] == '\t') {
                    tabEnd++;
                }
                out.add(TabIndentDiagnostic.build(sourceFile, fullSource(), lineNum + 1, lineText(lineNum), tab - lineStart, tabEnd - lineStart));
            }

            int indent = lines.indent(lineNum);
            int contentStart = lines.contentStart(lineNum);

            if (flowDepth == 0) {
                int kind = values.line(chars, indent, contentStart, lineEnd);
                if (kind == InlineValues.CONTINUATION) {
                    continue;
                }
                if (kind == InlineValues.NESTED) {
                    out.add(NestedValueDiagnostic.build(sourceFile, fullSource(), lineNum + 1, lineText(lineNum), indent));
                }
            }
            int prevFlowDepth = flowDepth;
            flowDepth += LineShapes.flowDelta(chars, contentStart, lineEnd);
            if (prevFlowDepth > 0 || flowDepth > 0 || firstChar == '}' || firstChar == ']') {
                continue;
            }

            if (PlainText.sequenceDash(chars, contentStart, lineEnd)) {
                pruneKeys(indent);
                indents.pushOrPop(indent);
                int keyStart = PlainText.afterIndicators(chars, contentStart, lineEnd);
                if (keyStart < lineEnd && unquotedColon(keyStart, lineEnd) > keyStart) {
                    for (int i = contentStart + 1; i <= keyStart; i++) {
                        if (!PlainText.blank(chars[i]) && PlainText.blank(chars[i - 1])) {
                            indents.push(indent + i - contentStart);
                        }
                    }
                }
                int itemStart = skipSpaces(contentStart + 1, lineEnd);
                if (itemStart < lineEnd) {
                    checkAnchor(lineNum, itemStart, lineEnd);
                    checkAlias(lineNum, itemStart, lineEnd);
                    checkScalar(lineNum, itemStart, lineEnd);
                }
                continue;
            }

            if (firstChar == '?') {
                complexKeyIndent = indent;
                pruneKeys(indent);
                continue;
            }
            if (firstChar == ':' && complexKeyIndent == indent) {
                complexKeyIndent = -1;
                continue;
            }

            int colon = unquotedColon(contentStart, lineEnd);
            if (colon > contentStart) {
                pruneKeys(indent);
                checkEntry(lineNum, contentStart, lineEnd, colon, indent);
                indents.pushOrPop(indent);
            } else if (firstChar == ':') {
                out.add(EmptyKeyDiagnostic.build(sourceFile, fullSource(), lineNum + 1, lineText(lineNum), indent));
            } else if (LineShapes.standaloneToken(chars, firstChar, contentStart, lineEnd)
                    && !LineShapes.blockScalarContent(lines, chars, lineNum, indent) && !LineShapes.flowContent(lines, chars, lineNum)) {
                out.add(InvalidSyntaxDiagnostic.build(sourceFile, fullSource(), lineNum + 1, lineText(lineNum), indent));
            }
        }
    }

    private void checkEntry(int lineNum, int contentStart, int lineEnd, int colon, int indent) {
        int keyStart = skipSpaces(contentStart, colon);
        int keyEnd = LineShapes.trimEnd(chars, keyStart, colon);

        char keyQuote = keyStart < keyEnd ? quoteChar(chars[keyStart]) : 0;
        if (keyQuote != 0 && !(keyEnd - keyStart >= 2 && chars[keyEnd - 1] == keyQuote)) {
            out.add(UnclosedQuoteDiagnostic.build(sourceFile, fullSource(), lineNum + 1, lineText(lineNum), keyStart - contentStart + indent, keyQuote, true));
        }

        if (keyStart == keyEnd) {
            out.add(EmptyKeyDiagnostic.build(sourceFile, fullSource(), lineNum + 1, lineText(lineNum), indent + colon - contentStart));
        }

        int expected = indents.aligned(indent);
        if (indent <= indents.top() && indent != expected) {
            out.add(IndentationDiagnostic.build(sourceFile, fullSource(), lineNum + 1, lineText(lineNum), indent, expected));
        }

        if (duplicateKeys) {
            checkDuplicateKey(lineNum, keyStart, keyEnd, indent);
        }

        int valStart = skipSpaces(colon + 1, lineEnd);
        if (valStart < lineEnd) {
            char valFirst = chars[valStart];
            checkAnchor(lineNum, valStart, lineEnd);
            checkAlias(lineNum, valStart, lineEnd);
            if ((valFirst == '\'' || valFirst == '"') && indexOf(valStart + 1, lineEnd, valFirst) < 0) {
                out.add(UnclosedQuoteDiagnostic.build(sourceFile, fullSource(), lineNum + 1, lineText(lineNum), indent + valStart - contentStart, valFirst, false));
            } else {
                checkScalar(lineNum, valStart, lineEnd);
            }
        }
    }

    private void checkDuplicateKey(int lineNum, int keyStart, int keyEnd, int indent) {
        String key = unquotedKey(keyStart, keyEnd);
        IntHashMap atLevel = keys.scope(indent);
        int first = atLevel.get(key);
        if (first != IntHashMap.ABSENT) {
            out.add(DuplicateKeyDiagnostic.build(sourceFile, fullSource(), key, lineNum + 1, lineText(lineNum), indent, first + 1, lineText(first), lines.indent(first)));
        } else {
            atLevel.put(key, lineNum);
        }
    }

    private void checkAnchor(int lineNum, int from, int to) {
        if (from >= to || chars[from] != '&') {
            return;
        }
        int end = wordEnd(from + 1, to);
        if (end == from + 1) {
            return;
        }
        String anchor = new String(chars, from + 1, end - from - 1);
        int column = from - lines.start(lineNum);
        int[] existing = anchors.get(anchor);
        if (existing == null) {
            anchors.put(anchor, new int[]{lineNum, column});
        } else if (warnings) {
            out.add(DuplicateAnchorDiagnostic.build(sourceFile, fullSource(), anchor, lineNum + 1, lineText(lineNum), column, existing[0] + 1, lineText(existing[0]), existing[1], anchors.keySet()));
        }
    }

    private void checkAlias(int lineNum, int from, int to) {
        if (from >= to || chars[from] != '*') {
            return;
        }
        int end = wordEnd(from + 1, to);
        if (end == from + 1) {
            return;
        }
        String alias = new String(chars, from + 1, end - from - 1);
        if (!anchors.containsKey(alias)) {
            out.add(UndefinedAliasDiagnostic.build(sourceFile, fullSource(), alias, lineNum + 1, lineText(lineNum), from - lines.start(lineNum)));
        }
    }

    private void checkScalar(int lineNum, int from, int to) {
        if (!warnings) {
            return;
        }
        int end = LineShapes.trimEnd(chars, from, to);
        if (from >= end) {
            return;
        }
        char c0 = chars[from];
        if (c0 == '"' || c0 == '\'' || c0 == '{' || c0 == '[' || c0 == '|' || c0 == '>' || c0 == '&' || c0 == '*' || c0 == '#') {
            return;
        }
        int column = from - lines.start(lineNum);
        if (SchemaChecks.legacyBoolean(chars, from, end)) {
            out.add(LegacyBooleanDiagnostic.build(sourceFile, fullSource(), lineNum + 1, lineText(lineNum), column, new String(chars, from, end - from)));
        } else if (SchemaChecks.legacyOctal(chars, from, end)) {
            out.add(LegacyOctalDiagnostic.build(sourceFile, fullSource(), lineNum + 1, lineText(lineNum), column, new String(chars, from, end - from)));
        }
    }

    private void pruneKeys(int indent) {
        if (duplicateKeys) {
            keys.prune(indent);
        }
    }

    private int wordEnd(int from, int to) {
        int end = from;
        while (end < to && Scan.isWord(chars[end])) {
            end++;
        }
        return end;
    }

    private @NotNull String unquotedKey(int from, int to) {
        if (to - from >= 2) {
            char q = chars[from];
            if ((q == '\'' || q == '"') && chars[to - 1] == q) {
                return new String(chars, from + 1, to - from - 2);
            }
        }
        return new String(chars, from, to - from);
    }

    private char quoteChar(char c) {
        return c == '\'' || c == '"' ? c : 0;
    }

    private int skipSpaces(int from, int to) {
        int i = from;
        while (i < to && chars[i] == ' ') {
            i++;
        }
        return i;
    }

    private int indexOf(int from, int to, char target) {
        for (int i = from; i < to; i++) {
            if (chars[i] == target) {
                return i;
            }
        }
        return -1;
    }

    private int unquotedColon(int from, int to) {
        int relative = Scan.unquotedColon(chars, from, to);
        return relative == Scan.NONE ? -1 : from + relative;
    }

    private @NotNull String lineText(int lineNum) {
        int start = lines.start(lineNum);
        return new String(chars, start, lines.end(lineNum) - start);
    }

    private @NotNull String fullSource() {
        if (fullSource == null) {
            int count = lines.count();
            StringBuilder sb = new StringBuilder(chars.length);
            for (int i = 0; i < count; i++) {
                if (i > 0) {
                    sb.append('\n');
                }
                int start = lines.start(i);
                sb.append(chars, start, lines.end(i) - start);
            }
            fullSource = sb.toString();
        }
        return fullSource;
    }
}
