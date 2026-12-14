package net.vansencool.lsyaml.binding.merge;

import net.vansencool.lsyaml.binding.Entries;
import net.vansencool.lsyaml.node.YamlNode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Merge rule of one config section, derived from the bound Java type.
 */
public sealed interface Shape permits Shape.Fixed, Shape.Open, Shape.Filled, Shape.Leaf {

    /**
     * Section whose keys the config class declares.
     *
     * @param fields   shape of each declared key
     * @param prune    whether undeclared disk keys are removed
     * @param defaults the config class defaults, or null when it has none
     */
    record Fixed(@NotNull Map<String, Shape> fields, boolean prune, @Nullable YamlNode defaults) implements Shape {
    }

    /**
     * Map section whose keys the disk file owns.
     *
     * @param value    shape of each entry
     * @param template defaults filled into each entry, or null
     * @param entries  handling of shipped entries the disk file lacks
     */
    record Open(@NotNull Shape value, @Nullable YamlNode template, @NotNull Entries entries) implements Shape {
    }

    /**
     * Adapter bound section that only gains missing keys from a template.
     *
     * @param template defaults filled into the section
     */
    record Filled(@NotNull YamlNode template) implements Shape {
    }

    /**
     * Section kept as the disk file has it.
     */
    record Leaf() implements Shape {
    }
}
