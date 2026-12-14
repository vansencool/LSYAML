package net.vansencool.lsyaml.writer;

import org.jetbrains.annotations.NotNull;

/**
 * Immutable settings of YAML output.
 */
public final class WriteOptions {

    private static final @NotNull WriteOptions DEFAULTS = new Builder().build();

    private final int indent;
    private final boolean comments;
    private final boolean emptyLines;
    private final boolean quoteStyles;

    private WriteOptions(@NotNull Builder builder) {
        this.indent = builder.indent;
        this.comments = builder.comments;
        this.emptyLines = builder.emptyLines;
        this.quoteStyles = builder.quoteStyles;
    }

    /**
     * Returns options with two space indentation that keep comments, empty lines and quote styles.
     */
    public static @NotNull WriteOptions defaults() {
        return DEFAULTS;
    }

    /**
     * Returns a builder starting from {@link #defaults()}.
     */
    public static @NotNull Builder builder() {
        return new Builder();
    }

    /**
     * Returns the spaces per nesting level.
     */
    public int indent() {
        return indent;
    }

    /**
     * Returns whether comments are written.
     */
    public boolean comments() {
        return comments;
    }

    /**
     * Returns whether empty lines are written.
     */
    public boolean emptyLines() {
        return emptyLines;
    }

    /**
     * Returns whether scalars keep their quote style, rather than being written plain where possible.
     */
    public boolean quoteStyles() {
        return quoteStyles;
    }

    /**
     * Builder of write options.
     */
    @SuppressWarnings("unused")
    public static final class Builder {

        private int indent = 2;
        private boolean comments = true;
        private boolean emptyLines = true;
        private boolean quoteStyles = true;

        private Builder() {
        }

        /**
         * Sets the spaces per nesting level.
         */
        public @NotNull Builder indent(int value) {
            if (value < 1) {
                throw new IllegalArgumentException("Indent is below one: " + value);
            }
            this.indent = value;
            return this;
        }

        /**
         * Sets whether comments are written.
         */
        public @NotNull Builder comments(boolean value) {
            this.comments = value;
            return this;
        }

        /**
         * Sets whether empty lines are written.
         */
        public @NotNull Builder emptyLines(boolean value) {
            this.emptyLines = value;
            return this;
        }

        /**
         * Sets whether scalars keep their quote style.
         */
        public @NotNull Builder quoteStyles(boolean value) {
            this.quoteStyles = value;
            return this;
        }

        /**
         * Returns the options.
         */
        public @NotNull WriteOptions build() {
            return new WriteOptions(this);
        }
    }
}
