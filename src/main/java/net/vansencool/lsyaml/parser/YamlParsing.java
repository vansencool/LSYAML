package net.vansencool.lsyaml.parser;

import net.vansencool.lsyaml.diagnostic.Diagnostic;
import net.vansencool.lsyaml.diagnostic.Severity;
import net.vansencool.lsyaml.exceptions.YamlParseException;
import net.vansencool.lsyaml.node.AdjacentLine;
import net.vansencool.lsyaml.node.MapNode;
import net.vansencool.lsyaml.node.ScalarNode;
import net.vansencool.lsyaml.node.YamlNode;
import net.vansencool.lsyaml.parser.diagnostic.InvalidSyntaxDiagnostic;
import net.vansencool.lsyaml.parser.parse.AnchorResolver;
import net.vansencool.lsyaml.parser.parse.Anchors;
import net.vansencool.lsyaml.parser.parse.Cursor;
import net.vansencool.lsyaml.parser.parse.ParseSession;
import net.vansencool.lsyaml.parser.source.LineIndex;
import net.vansencool.lsyaml.parser.source.Source;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Entry point that parses YAML text into a node tree over source offsets.
 */
public final class YamlParsing {

    private YamlParsing() {
    }

    /**
     * Returns the root node parsed from YAML text with the given options.
     */
    public static @NotNull YamlNode parse(@NotNull String yaml, @NotNull ParseOptions options) {
        if (options.validates()) {
            List<Diagnostic> issues = new ArrayList<>();
            YamlNode node;
            try {
                node = parseInternal(yaml, options, issues);
            } catch (YamlParseException e) {
                merge(issues, e.diagnostics());
                throw new YamlParseException(issues);
            }
            for (Diagnostic issue : issues) {
                if (issue.severity() == Severity.ERROR) {
                    throw new YamlParseException(issues);
                }
            }
            return node;
        }
        return parseInternal(yaml, options, null);
    }

    /**
     * Returns the root node and collects strict validation diagnostics into the given list.
     */
    public static @NotNull YamlNode parseDetailed(@NotNull String yaml, @NotNull ParseOptions options, @NotNull List<Diagnostic> issues) {
        return parseInternal(yaml, options, issues);
    }

    private static @NotNull YamlNode parseInternal(@NotNull String yaml, @NotNull ParseOptions options, List<Diagnostic> issues) {
        if (yaml.isEmpty() || isBlank(yaml)) {
            return new MapNode();
        }

        Source source = new Source(yaml);
        LineIndex lines = new LineIndex(source);
        YamlValidator validator = issues != null ? options.validator() : null;
        if (validator != null) {
            if (options.parallelValidation() && source.length() >= options.parallelThreshold()) {
                return parseValidatingInParallel(source, lines, options, validator, issues);
            }
            validator.validate(source, lines, null, issues);
        }
        return parseTree(source, lines, options);
    }

    private static @NotNull YamlNode parseValidatingInParallel(@NotNull Source source, @NotNull LineIndex lines, @NotNull ParseOptions options, @NotNull YamlValidator validator, @NotNull List<Diagnostic> issues) {
        List<Diagnostic> found = new ArrayList<>();
        CompletableFuture<Void> validation = CompletableFuture.runAsync(() -> validator.validate(source, lines, null, found));
        YamlNode result = null;
        RuntimeException parseFailure = null;
        try {
            result = parseTree(source, lines, options);
        } catch (RuntimeException e) {
            parseFailure = e;
        }
        validation.join();
        issues.addAll(found);
        if (result != null) {
            return result;
        }
        if (parseFailure instanceof YamlParseException e) {
            merge(found, e.diagnostics());
        }
        if (!found.isEmpty()) {
            throw new YamlParseException(found);
        }
        throw parseFailure;
    }

    private static @NotNull YamlNode parseTree(@NotNull Source source, @NotNull LineIndex lines, @NotNull ParseOptions options) {
        Cursor cursor = new Cursor(source, lines);
        ParseSession session = new ParseSession(cursor, options);

        List<AdjacentLine> pending = session.skipBlanksAndComments();

        if (!cursor.hasMore()) {
            MapNode empty = new MapNode();
            empty.setLeadingLines(pending);
            return empty;
        }

        String anchor = Anchors.anchorOnly(cursor.trimmedContent());
        if (anchor != null) {
            cursor.advance();
            List<AdjacentLine> more = session.skipBlanksAndComments();
            if (!more.isEmpty()) {
                pending = new ArrayList<>(pending);
                pending.addAll(more);
            }
            if (!cursor.hasMore()) {
                ScalarNode empty = new ScalarNode(null);
                empty.getMetadata().setAnchor(anchor);
                empty.setLeadingLines(pending);
                return empty;
            }
        }

        char firstChar = cursor.firstChar();
        YamlNode result;
        if (cursor.sequenceDash()) {
            result = session.list().parse(0, pending);
        } else if (firstChar == '{' || firstChar == '[') {
            result = session.flow(cursor.trimmedContent(), firstChar);
            cursor.advance();
            if (!pending.isEmpty()) result.setLeadingLines(pending);
            List<AdjacentLine> trailing = session.skipBlanksAndComments();
            if (!trailing.isEmpty()) result.setTrailingLines(trailing);
        } else {
            result = session.map().parse(0, pending);
        }
        requireEnd(cursor.line(), source, lines);

        if (anchor != null) {
            result.getMetadata().setAnchor(anchor);
            session.markAnchor(result);
        }

        List<YamlNode> anchored = session.anchored();
        List<MapNode.MapEntry> mergeEntries = session.mergeEntries();
        if (anchored != null && mergeEntries != null) {
            AnchorResolver.resolve(anchored, mergeEntries);
        }
        return result;
    }

    /**
     * Appends parser diagnostics to validator diagnostics, skipping any the validator already reported at the same line.
     */
    public static void merge(@NotNull List<Diagnostic> issues, @NotNull List<Diagnostic> found) {
        for (Diagnostic diagnostic : found) {
            boolean reported = false;
            for (Diagnostic issue : issues) {
                if (issue.line() == diagnostic.line() && issue.title().equals(diagnostic.title())) {
                    reported = true;
                    break;
                }
            }
            if (!reported) {
                issues.add(diagnostic);
            }
        }
    }

    private static void requireEnd(int from, @NotNull Source source, @NotNull LineIndex lines) {
        for (int line = from; line < lines.count(); line++) {
            char first = lines.firstChar(line);
            if (first != 0 && first != '#') {
                char[] chars = source.chars();
                String text = new String(chars, lines.start(line), lines.end(line) - lines.start(line));
                throw new YamlParseException(List.of(InvalidSyntaxDiagnostic.build(null, new String(chars), line + 1, text, lines.indent(line))));
            }
        }
    }

    private static boolean isBlank(@NotNull String yaml) {
        for (int i = 0; i < yaml.length(); i++) {
            char c = yaml.charAt(i);
            if (c != ' ' && c != '\t' && c != '\n' && c != '\r') return false;
        }
        return true;
    }
}
