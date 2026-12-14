package net.vansencool.lsyaml.parser;

import net.vansencool.lsyaml.parser.validate.BlockValidator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Immutable settings of one YAML parse.
 */
@SuppressWarnings("unused")
public final class ParseOptions {

    /**
     * Default document size in characters from which parallel validation starts.
     */
    public static final int DEFAULT_PARALLEL_THRESHOLD = 100 * 1024;

    private static final @NotNull ParseOptions DEFAULTS = new Builder().build();
    private static final @NotNull ParseOptions LENIENT = new Builder().validation(Validation.NONE).build();

    private final @NotNull Validation validation;
    private final @Nullable Supplier<YamlValidator> custom;
    private final @NotNull DuplicateKeys duplicateKeys;
    private final boolean warnings;
    private final boolean parallelValidation;
    private final int parallelThreshold;

    private ParseOptions(@NotNull Builder builder) {
        this.validation = builder.validation;
        this.custom = builder.custom;
        this.duplicateKeys = builder.duplicateKeys;
        this.warnings = builder.warnings;
        this.parallelValidation = builder.parallelValidation;
        this.parallelThreshold = builder.parallelThreshold;
    }

    /**
     * Returns options with standard validation where the last duplicate key wins.
     */
    public static @NotNull ParseOptions defaults() {
        return DEFAULTS;
    }

    /**
     * Returns options without validation, which still throw for errors the parser detects and may return an inaccurate result without notice for invalid YAML it does not detect.
     */
    public static @NotNull ParseOptions lenient() {
        return LENIENT;
    }

    /**
     * Returns a builder starting from {@link #defaults()}.
     */
    public static @NotNull Builder builder() {
        return new Builder();
    }

    /**
     * Returns a builder starting from these options.
     */
    public @NotNull Builder toBuilder() {
        Builder builder = new Builder();
        builder.validation = validation;
        builder.custom = custom;
        builder.duplicateKeys = duplicateKeys;
        builder.warnings = warnings;
        builder.parallelValidation = parallelValidation;
        builder.parallelThreshold = parallelThreshold;
        return builder;
    }

    /**
     * Returns the validation level.
     */
    public @NotNull Validation validation() {
        return validation;
    }

    /**
     * Returns the duplicate key handling.
     */
    public @NotNull DuplicateKeys duplicateKeys() {
        return duplicateKeys;
    }

    /**
     * Returns whether duplicate anchors and YAML 1.1 scalar forms are reported as warnings.
     */
    public boolean warnings() {
        return warnings;
    }

    /**
     * Returns whether validation runs on a second thread for documents past the threshold.
     */
    public boolean parallelValidation() {
        return parallelValidation;
    }

    /**
     * Returns the document size in characters from which parallel validation starts.
     */
    public int parallelThreshold() {
        return parallelThreshold;
    }

    /**
     * Returns whether a validator runs.
     */
    public boolean validates() {
        return validation != Validation.NONE;
    }

    /**
     * Returns a fresh validator for one parse, or null without validation.
     */
    public @Nullable YamlValidator validator() {
        return switch (validation) {
            case NONE -> null;
            case STANDARD -> BlockValidator.create(duplicateKeys == DuplicateKeys.ERROR, warnings);
            case CUSTOM -> custom.get();
        };
    }

    /**
     * Builder of parse options.
     */
    public static final class Builder {

        private @NotNull Validation validation = Validation.STANDARD;
        private @Nullable Supplier<YamlValidator> custom;
        private @NotNull DuplicateKeys duplicateKeys = DuplicateKeys.LAST;
        private boolean warnings;
        private boolean parallelValidation;
        private int parallelThreshold = DEFAULT_PARALLEL_THRESHOLD;

        private Builder() {
        }

        /**
         * Sets the validation level.
         */
        public @NotNull Builder validation(@NotNull Validation value) {
            if (value == Validation.CUSTOM) {
                throw new IllegalArgumentException("Pass a validator supplier with validator(Supplier) for custom validation");
            }
            this.validation = value;
            this.custom = null;
            return this;
        }

        /**
         * Sets a supplier of a fresh custom validator per parse.
         */
        public @NotNull Builder validator(@NotNull Supplier<YamlValidator> value) {
            this.validation = Validation.CUSTOM;
            this.custom = value;
            return this;
        }

        /**
         * Sets the duplicate key handling.
         */
        public @NotNull Builder duplicateKeys(@NotNull DuplicateKeys value) {
            this.duplicateKeys = value;
            return this;
        }

        /**
         * Sets whether duplicate anchors and YAML 1.1 scalar forms are reported as warnings, which only {@code parseDetailed} returns.
         */
        public @NotNull Builder warnings(boolean value) {
            this.warnings = value;
            return this;
        }

        /**
         * Sets whether validation runs on a second thread for documents past the threshold.
         */
        public @NotNull Builder parallelValidation(boolean value) {
            this.parallelValidation = value;
            return this;
        }

        /**
         * Sets the document size in characters from which parallel validation starts.
         */
        public @NotNull Builder parallelThreshold(int value) {
            if (value < 0) {
                throw new IllegalArgumentException("Parallel threshold is negative: " + value);
            }
            this.parallelThreshold = value;
            return this;
        }

        /**
         * Returns the options.
         */
        public @NotNull ParseOptions build() {
            if (validation != Validation.STANDARD) {
                if (duplicateKeys == DuplicateKeys.ERROR) {
                    throw new IllegalStateException("DuplicateKeys.ERROR needs STANDARD validation, found " + validation);
                }
                if (warnings) {
                    throw new IllegalStateException("Warnings need STANDARD validation, found " + validation);
                }
            }
            return new ParseOptions(this);
        }
    }
}
