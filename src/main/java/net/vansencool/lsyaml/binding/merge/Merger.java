package net.vansencool.lsyaml.binding.merge;

import net.vansencool.lsyaml.binding.Entries;
import net.vansencool.lsyaml.logger.LSYAMLLogger;
import net.vansencool.lsyaml.node.MapNode;
import net.vansencool.lsyaml.node.ScalarNode;
import net.vansencool.lsyaml.node.YamlNode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Merge of a disk config with its shipped config, following a shape tree.
 */
public final class Merger {

    private static final @NotNull Shape UNBOUND_KEEP = new Shape.Fixed(Map.of(), false, null);
    private static final @NotNull Shape UNBOUND_PRUNE = new Shape.Fixed(Map.of(), true, null);

    private boolean changed;

    private Merger() {
    }

    /**
     * Returns the disk config merged with the shipped config, and whether anything was added or removed.
     */
    public static @NotNull Result merge(@NotNull MapNode disk, @NotNull MapNode shipped, @NotNull Shape.Fixed root) {
        Merger merger = new Merger();
        MapNode merged = merger.fixed(disk, shipped, root, "");
        return new Result(merged, merger.changed);
    }

    private @NotNull YamlNode node(@NotNull YamlNode disk, @Nullable YamlNode shipped, @NotNull Shape shape, @NotNull String path) {
        if (!(disk instanceof MapNode diskMap)) {
            return disk;
        }
        MapNode shippedMap = shipped instanceof MapNode m ? m : null;
        if (shape instanceof Shape.Fixed fixed) {
            MapNode source = shippedMap != null ? shippedMap : fixed.defaults() instanceof MapNode defaults ? defaults : null;
            return fixed(diskMap, source, fixed, path);
        }
        if (shape instanceof Shape.Open open) {
            return open(diskMap, shippedMap, open, path);
        }
        if (shape instanceof Shape.Filled filled) {
            return fill(fill(diskMap, shippedMap), filled.template() instanceof MapNode template ? template : null);
        }
        return disk;
    }

    private @NotNull MapNode fixed(@NotNull MapNode disk, @Nullable MapNode shipped, @NotNull Shape.Fixed shape, @NotNull String path) {
        MapNode out = start(disk, shipped);
        Set<String> done = new HashSet<>();
        Shape unbound = shape.prune() ? UNBOUND_PRUNE : UNBOUND_KEEP;
        if (shipped != null) {
            for (MapNode.MapEntry shippedEntry : shipped.entries()) {
                String key = shippedEntry.getKey();
                Shape child = shape.fields().getOrDefault(key, unbound);
                MapNode.MapEntry diskEntry = disk.getEntry(key);
                MapNode.MapEntry entry;
                if (diskEntry != null) {
                    YamlNode value = node(diskEntry.getValue(), shippedEntry.getValue(), child, path + key + ".");
                    entry = new MapNode.MapEntry(key, value, diskEntry.getKeyStyle());
                } else {
                    entry = missing(shippedEntry, child);
                    changed = true;
                }
                entry.setLeadingLines(new ArrayList<>(shippedEntry.getLeadingLines()));
                entry.setInlineComment(shippedEntry.getInlineComment());
                out.putEntry(entry);
                done.add(key);
            }
        }
        for (MapNode.MapEntry diskEntry : disk.entries()) {
            String key = diskEntry.getKey();
            if (done.contains(key)) {
                continue;
            }
            Shape child = shape.fields().get(key);
            if (child == null && shape.prune()) {
                LSYAMLLogger.warn("Removed unknown config key '" + path + key + "' (was: " + describe(diskEntry.getValue()) + ")");
                changed = true;
                continue;
            }
            MapNode.MapEntry entry = diskEntry.copy();
            if (child != null) {
                entry.setValue(node(diskEntry.getValue(), null, child, path + key + "."));
            }
            out.putEntry(entry);
        }
        return out;
    }

    private @NotNull MapNode open(@NotNull MapNode disk, @Nullable MapNode shipped, @NotNull Shape.Open shape, @NotNull String path) {
        MapNode out = start(disk, shipped);
        for (MapNode.MapEntry diskEntry : disk.entries()) {
            String key = diskEntry.getKey();
            MapNode.MapEntry shippedEntry = shipped != null ? shipped.getEntry(key) : null;
            YamlNode source = shippedEntry != null ? combined(shippedEntry.getValue(), shape.template()) : shape.template();
            YamlNode value = node(diskEntry.getValue(), source, shape.value(), path + key + ".");
            MapNode.MapEntry entry = diskEntry.copy();
            entry.setValue(value);
            if (shippedEntry != null) {
                entry.setLeadingLines(new ArrayList<>(shippedEntry.getLeadingLines()));
                entry.setInlineComment(shippedEntry.getInlineComment());
            }
            out.putEntry(entry);
        }
        if (shape.entries() == Entries.ALWAYS && shipped != null) {
            for (MapNode.MapEntry shippedEntry : shipped.entries()) {
                if (disk.getEntry(shippedEntry.getKey()) == null) {
                    out.putEntry(shippedEntry.copy());
                    changed = true;
                }
            }
        }
        return out;
    }

    private @NotNull MapNode fill(@NotNull MapNode disk, @Nullable MapNode source) {
        if (source == null) {
            return disk;
        }
        MapNode out = start(disk, null);
        for (MapNode.MapEntry diskEntry : disk.entries()) {
            MapNode.MapEntry entry = diskEntry.copy();
            MapNode.MapEntry sourceEntry = source.getEntry(diskEntry.getKey());
            if (sourceEntry != null && diskEntry.getValue() instanceof MapNode diskChild && sourceEntry.getValue() instanceof MapNode sourceChild) {
                entry.setValue(fill(diskChild, sourceChild));
            }
            out.putEntry(entry);
        }
        for (MapNode.MapEntry sourceEntry : source.entries()) {
            if (disk.getEntry(sourceEntry.getKey()) == null) {
                out.putEntry(sourceEntry.copy());
                changed = true;
            }
        }
        return out;
    }

    /**
     * Returns a source holding every key of the primary node plus the keys only the fallback has.
     */
    private static @NotNull YamlNode combined(@NotNull YamlNode primary, @Nullable YamlNode fallback) {
        if (!(primary instanceof MapNode primaryMap) || !(fallback instanceof MapNode fallbackMap)) {
            return primary;
        }
        MapNode out = start(primaryMap, null);
        for (MapNode.MapEntry primaryEntry : primaryMap.entries()) {
            MapNode.MapEntry entry = primaryEntry.copy();
            MapNode.MapEntry fallbackEntry = fallbackMap.getEntry(primaryEntry.getKey());
            if (fallbackEntry != null) {
                entry.setValue(combined(primaryEntry.getValue(), fallbackEntry.getValue()));
            }
            out.putEntry(entry);
        }
        for (MapNode.MapEntry fallbackEntry : fallbackMap.entries()) {
            if (primaryMap.getEntry(fallbackEntry.getKey()) == null) {
                out.putEntry(fallbackEntry.copy());
            }
        }
        return out;
    }

    private static @NotNull MapNode.MapEntry missing(@NotNull MapNode.MapEntry shippedEntry, @NotNull Shape child) {
        if (child instanceof Shape.Open open && open.entries() == Entries.NEVER) {
            return new MapNode.MapEntry(shippedEntry.getKey(), new MapNode(), shippedEntry.getKeyStyle());
        }
        return shippedEntry.copy();
    }

    private static @NotNull MapNode start(@NotNull MapNode disk, @Nullable MapNode shipped) {
        MapNode out = new MapNode(disk.getMetadata());
        out.setEmptyLinesBefore(disk.getEmptyLinesBefore());
        out.setCommentsBefore(disk.getCommentsBefore());
        out.setStyle(disk.getStyle());
        MapNode trailing = shipped != null ? shipped : disk;
        out.setTrailingComments(trailing.getTrailingComments());
        out.setTrailingEmptyLines(trailing.getTrailingEmptyLines());
        return out;
    }

    private static @NotNull String describe(@NotNull YamlNode node) {
        return node instanceof ScalarNode scalar ? String.valueOf(scalar.getValue()) : node.getType().name().toLowerCase();
    }

    /**
     * Merged config and whether the merge added or removed anything.
     *
     * @param node    the merged config
     * @param changed whether the disk file needs rewriting
     */
    public record Result(@NotNull MapNode node, boolean changed) {
    }
}
