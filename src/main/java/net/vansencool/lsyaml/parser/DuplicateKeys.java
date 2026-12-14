package net.vansencool.lsyaml.parser;

/**
 * Handling of a key that repeats within one mapping.
 */
public enum DuplicateKeys {

    /**
     * The last value wins silently.
     */
    LAST,

    /**
     * The first value wins silently.
     */
    FIRST,

    /**
     * The last value wins and a warning is logged.
     */
    WARN_LAST,

    /**
     * The first value wins and a warning is logged.
     */
    WARN_FIRST,

    /**
     * The document fails validation with a diagnostic at the repeated key.
     */
    ERROR
}
