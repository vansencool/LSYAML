package net.vansencool.lsyaml.binding;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Merge settings of a config field, or defaults for every field in a config class.
 *
 * <p>The nearest setting wins: the field, then the field's config class, then the class that declares
 * the field and its enclosing classes, then the built in defaults of {@link Prune#PRUNE} and {@link Entries#ONCE}.</p>
 *
 * <p>{@link #prune()} applies to config class fields and {@link #entries()} applies to {@code Map} fields.
 * Setting either on the wrong kind of field fails at load.</p>
 *
 * <p><b>Example:</b></p>
 * <pre>{@code
 * @Merge(prune = Prune.KEEP)
 * public static Database database = new Database();
 *
 * @Merge(entries = Entries.ALWAYS)
 * public static Map<String, String> messages = new LinkedHashMap<>();
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.FIELD})
public @interface Merge {

    /**
     * Handling of disk keys a config class does not declare.
     *
     * @return the prune setting
     */
    Prune prune() default Prune.INHERIT;

    /**
     * Handling of shipped map entries the disk file lacks.
     *
     * @return the entries setting
     */
    Entries entries() default Entries.INHERIT;
}
