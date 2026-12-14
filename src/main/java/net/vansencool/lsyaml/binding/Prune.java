package net.vansencool.lsyaml.binding;

/**
 * Handling of keys in the disk file that a config class does not declare.
 */
public enum Prune {

    /**
     * The nearest enclosing setting applies, or {@link #PRUNE} when none is set.
     */
    INHERIT,

    /**
     * Undeclared keys are removed from the disk file and logged.
     */
    PRUNE,

    /**
     * Undeclared keys stay in the disk file.
     */
    KEEP
}
