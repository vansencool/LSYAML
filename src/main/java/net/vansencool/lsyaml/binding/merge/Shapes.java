package net.vansencool.lsyaml.binding.merge;

import net.vansencool.lsyaml.binding.ConfigAdapter;
import net.vansencool.lsyaml.binding.Entries;
import net.vansencool.lsyaml.binding.Merge;
import net.vansencool.lsyaml.binding.Prune;
import net.vansencool.lsyaml.binding.adapter.AdapterRegistry;
import net.vansencool.lsyaml.binding.convert.write.NodeWriter;
import net.vansencool.lsyaml.binding.key.FieldKeys;
import net.vansencool.lsyaml.binding.type.TypeKinds;
import net.vansencool.lsyaml.node.YamlNode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Builder of the shape tree of a config class.
 */
public final class Shapes {

    private final @NotNull Set<Class<?>> building = new HashSet<>();

    private Shapes() {
    }

    /**
     * Returns the shape of a root config class and its static fields.
     */
    public static @NotNull Shape.Fixed of(@NotNull Class<?> root) {
        Shapes shapes = new Shapes();
        Map<String, Shape> fields = new LinkedHashMap<>();
        for (Field field : root.getDeclaredFields()) {
            if (!FieldKeys.skipsStatic(field)) {
                fields.put(FieldKeys.keyForField(field), shapes.field(field));
            }
        }
        return new Shape.Fixed(fields, prune(null, root), null);
    }

    private @NotNull Shape field(@NotNull Field field) {
        Shape shape = type(field.getGenericType(), field);
        Merge merge = field.getAnnotation(Merge.class);
        if (merge != null && merge.prune() != Prune.INHERIT && !(shape instanceof Shape.Fixed)) {
            throw new IllegalStateException("@Merge(prune) applies to config class fields, found " + describe(field));
        }
        if (merge != null && merge.entries() != Entries.INHERIT && !(shape instanceof Shape.Open)) {
            throw new IllegalStateException("@Merge(entries) applies to Map fields, found " + describe(field));
        }
        return shape;
    }

    private @NotNull Shape type(@NotNull Type type, @NotNull Field field) {
        Class<?> raw = raw(type);
        if (Map.class.isAssignableFrom(raw)) {
            Type valueType = type instanceof ParameterizedType pt && pt.getActualTypeArguments().length == 2 ? pt.getActualTypeArguments()[1] : Object.class;
            Shape value = type(valueType, field);
            return new Shape.Open(value, template(value, raw(valueType)), entries(field));
        }
        ConfigAdapter<?> adapter = AdapterRegistry.adapter(raw);
        if (adapter != null) {
            YamlNode template = adapterTemplate(adapter);
            return template != null ? new Shape.Filled(template) : new Shape.Leaf();
        }
        if (TypeKinds.isBranchType(raw)) {
            TypeKinds.requireFieldBound(raw);
            Shape.Fixed fixed = fixed(raw, field);
            return fixed.fields().isEmpty() ? new Shape.Leaf() : fixed;
        }
        return new Shape.Leaf();
    }

    private @NotNull Shape.Fixed fixed(@NotNull Class<?> type, @NotNull Field via) {
        if (!building.add(type)) {
            throw new IllegalStateException("Config type " + type.getName() + " contains itself, which a merge cannot walk");
        }
        Map<String, Shape> fields = new LinkedHashMap<>();
        for (Field field : type.getDeclaredFields()) {
            if (!FieldKeys.shouldIgnore(field)) {
                fields.put(FieldKeys.keyForField(field), field(field));
            }
        }
        building.remove(type);
        return new Shape.Fixed(fields, prune(via, type), defaults(type));
    }

    private static @Nullable YamlNode template(@NotNull Shape value, @NotNull Class<?> type) {
        if (value instanceof Shape.Filled filled) {
            return filled.template();
        }
        if (!(value instanceof Shape.Fixed fixed)) {
            return null;
        }
        if (fixed.defaults() == null) {
            throw new IllegalStateException("Config type " + type.getName() + " needs a no argument constructor for its defaults");
        }
        return fixed.defaults();
    }

    private static @Nullable YamlNode defaults(@NotNull Class<?> type) {
        try {
            var constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            return NodeWriter.convertToNode(constructor.newInstance(), type);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static @Nullable YamlNode adapterTemplate(@NotNull ConfigAdapter adapter) {
        Object template = adapter.template();
        return template != null ? adapter.toNode(template) : null;
    }

    private static boolean prune(@Nullable Field field, @NotNull Class<?> type) {
        Prune setting = field != null ? pruneOf(field.getAnnotation(Merge.class)) : Prune.INHERIT;
        if (setting == Prune.INHERIT) {
            setting = pruneOf(type.getAnnotation(Merge.class));
        }
        for (Class<?> c = field != null ? field.getDeclaringClass() : type.getEnclosingClass(); setting == Prune.INHERIT && c != null; c = c.getEnclosingClass()) {
            setting = pruneOf(c.getAnnotation(Merge.class));
        }
        return setting != Prune.KEEP;
    }

    private static @NotNull Entries entries(@NotNull Field field) {
        Merge merge = field.getAnnotation(Merge.class);
        Entries setting = merge != null ? merge.entries() : Entries.INHERIT;
        for (Class<?> c = field.getDeclaringClass(); setting == Entries.INHERIT && c != null; c = c.getEnclosingClass()) {
            Merge classMerge = c.getAnnotation(Merge.class);
            setting = classMerge != null ? classMerge.entries() : Entries.INHERIT;
        }
        return setting == Entries.INHERIT ? Entries.ONCE : setting;
    }

    private static @NotNull Prune pruneOf(@Nullable Merge merge) {
        return merge != null ? merge.prune() : Prune.INHERIT;
    }

    private static @NotNull Class<?> raw(@NotNull Type type) {
        if (type instanceof Class<?> c) {
            return c;
        }
        if (type instanceof ParameterizedType pt && pt.getRawType() instanceof Class<?> c) {
            return c;
        }
        return Object.class;
    }

    private static @NotNull String describe(@NotNull Field field) {
        return field.getDeclaringClass().getSimpleName() + "." + field.getName();
    }
}
