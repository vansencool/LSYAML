package net.vansencool.lsyaml.binding;

/**
 * Handling of shipped map entries that the disk file lacks.
 */
public enum Entries {

    /**
     * The nearest enclosing setting applies, or {@link #ONCE} when none is set.
     */
    INHERIT,

    /**
     * Missing shipped entries are added back on every load.
     */
    ALWAYS,

    /**
     * Shipped entries are copied only when the map is missing from the disk file.
     */
    ONCE,

    /**
     * Shipped entries are never copied, and a missing map starts empty.
     */
    NEVER
}
