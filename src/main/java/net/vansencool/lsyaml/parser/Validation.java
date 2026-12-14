package net.vansencool.lsyaml.parser;

/**
 * Level of validation run against a document before it is returned.
 */
public enum Validation {

    /**
     * No validation pass, so only errors the parser detects are thrown and invalid YAML may yield an inaccurate result without notice.
     */
    NONE,

    /**
     * Every YAML 1.2 validity error.
     */
    STANDARD,

    /**
     * A caller supplied validator.
     */
    CUSTOM
}
