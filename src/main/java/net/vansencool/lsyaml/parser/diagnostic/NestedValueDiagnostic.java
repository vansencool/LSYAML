package net.vansencool.lsyaml.parser.diagnostic;

import net.vansencool.lsyaml.diagnostic.Diagnostic;
import net.vansencool.lsyaml.diagnostic.Severity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Diagnostic for an entry indented under a key that already holds an inline value.
 */
public final class NestedValueDiagnostic {

    private NestedValueDiagnostic() {
    }

    /**
     * @param sourceFile file name shown in the location header, may be null
     * @param fullSource the whole document, used to render the fix
     * @param line       one based source line
     * @param text       content of the offending line
     * @param indent     indentation of the line
     * @return diagnostic describing the nested entry
     */
    public static @NotNull Diagnostic build(@Nullable String sourceFile, @NotNull String fullSource, int line, @NotNull String text, int indent) {
        return Diagnostic.builder()
                .severity(Severity.ERROR)
                .sourceFile(sourceFile)
                .fullSource(fullSource)
                .at(line, text)
                .highlight(indent, text.length())
                .title("mapping values are not allowed here")
                .label("indented under a key that already has a value")
                .help("align this entry with its siblings, or move the parent's value into a nested block")
                .build();
    }
}
