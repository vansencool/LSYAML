<div align="center">

# **LSYAML**
### *Lightning fast, format-preserving YAML parser for Java*

**A modern YAML library built for speed and flexibility**

Fast, readable, flexible, format-preserving.  
LSYAML offers lightning-fast parsing while retaining the original formatting of your YAML files.

</div>

---

## Features at a glance

- Very fast parsing (**over 10-20x faster than SnakeYAML** in [large-scale benchmarks](#benchmarks))
- **Full format preservation** - comments, empty lines, indentation retained
- **Lenient or validating** parsing, with optional warnings and duplicate key errors
- **Runtime editing** of YAML nodes
- Anchors and aliases support (`&anchor`, `*alias`)
- Flow and block style collections
- Multi-line strings support via `|` or `>`
- Complex key support (maps as keys)
- Config binding API for easy YAML-to-Java mapping

---

<div align="center">

## **Installation**

Check out the [Repository](https://repo.vansencool.net/artifact/net.vansencool/LSYAML) for previous versions and snapshots.

### **Gradle**
</div>

```groovy
repositories {
    maven { url 'https://repository.vansencool.net' }
}

dependencies {
    implementation 'net.vansencool:LSYAML:2.0.5'
}
```

<div align="center">

### **Maven**

</div>

```xml
<repository>
    <id>vansencool</id>
    <url>https://repository.vansencool.net</url>
</repository>

<dependency>
    <groupId>net.vansencool</groupId>
    <artifactId>LSYAML</artifactId>
    <version>2.0.5</version>
</dependency>
```

---

## Quick Start

### Parsing YAML

```java
String yaml = """
    app:
      name: MyApp
      version: 1.0.0
      debug: true
    """;

MapNode node = LSYAML.parse(yaml);

// Easy path-based access
String name = node.getString("app.name"); // "MyApp"
String version = node.getString("app.version"); // "1.0.0"
Boolean debug = node.getBoolean("app.debug"); // true

// Or navigate manually
MapNode app = node.getMap("app");
```

### Modifying Values

```java
MapNode config = LSYAML.parse(yaml);

// Navigate to nested map and modify directly (put returns the node for chaining)
config.getMap("database").getMap("pool")
    .put("min", 5)
    .put("max", 100);

// Comments and formatting preserved!
String output = config.toYaml();
```

---

## Config Binding API

Bind YAML files directly to Java static fields - the easiest way to manage configuration.

Uppercase field names are automatically converted to lowercase YAML keys.

```java
@ConfigFile("config.yml")
public class MyConfig {
    public static String NAME = "MyServer";
    public static int PORT = 25565;
    public static boolean DEBUG = false;
    
    @Comment("List of enabled features")
    public static List<String> FEATURES = List.of("auth", "logging");
    
    public static Database DATABASE = new Database();
    
    public static class Database {
        public String HOST = "localhost";
        public int PORT = 3306;
        
        public Credentials CREDENTIALS = new Credentials();
        
        public static class Credentials {
            public String USER = "admin";
            public String PASSWORD = "secret";
        }
    }
}
```

Load it with a single line:

```java
ConfigLoader.load(MyConfig.class);
System.out.println(MyConfig.NAME);
System.out.println(MyConfig.DATABASE.HOST);
System.out.println(MyConfig.DATABASE.CREDENTIALS.USER);
// Reload later if needed:
ConfigLoader.reload(MyConfig.class);
// Or, to reload all configs:
ConfigLoader.reload();
```

It will also automatically generate the full YAML file for you (if it doesn't exist.)

---

## Key Difference vs SnakeYAML

LSYAML **preserves everything** when parsing:

- Comments (standalone and inline)
- Empty lines
- Original indentation
- Key quoting style
- Collection style (flow vs block)

SnakeYAML **does not preserve formatting** - writing back produces reformatted output,
losing original comments, spacing, and document structure.

> LSYAML keeps your YAML files looking exactly as before.

---

## Benchmarks

Benchmarks performed using JMH on:

* **CPU:** AMD Ryzen 9 9900X3D
* **RAM:** 32 GB DDR5 (5200 MT/s, one ram stick)
* **JVM:** 26 (GraalVM), run with `-XX:+UseCompactObjectHeaders`
* **OS:** Linux 6.8
* **LSYAML Version:** 2.0.0

`-XX:+UseCompactObjectHeaders` (JDK 24+) shrinks object headers and helps every parser; the throughput table below uses it for all four columns.

---

### Throughput (higher is better)

Parsing runs in one of these modes:

- **Lenient** (`ParseOptions.lenient()`) - no validation, maximum speed. Lenient is not "accept any file": it still throws for errors the parser itself detects, such as a line it cannot read. For invalid YAML it does not detect, it may return an inaccurate result without any warning, so use a validating mode for files you do not control.
- **Standard validator** (`ParseOptions.defaults()`) - every validity error with full Rust-style diagnostics.
- **Standard validator with warnings** (`ParseOptions.builder().warnings(true).build()`) - also warns about duplicate anchors and YAML 1.1 scalar forms such as `yes` read as a boolean. Warnings are returned by `parseDetailed`.

Duplicate keys are a separate setting, `ParseOptions.builder().duplicateKeys(...)`: `LAST` (the default, same as SnakeYAML), `FIRST`, `WARN_LAST`, `WARN_FIRST`, or `ERROR` to fail validation with a diagnostic at the repeated key.

Hot throughput (JMH, steady state) across four workloads:

| Workload | Lenient      | Standard validator | Standard + warnings + duplicate keys | SnakeYAML    |
| -------- | ------------ | ------------------ | ------------------------------------ | ------------ |
| Simple   | 7265 ops/ms  | 3357 ops/ms        | 2646 ops/ms    | 267 ops/ms   |
| Medium   | 556 ops/ms   | 432 ops/ms         | 374 ops/ms     | 40 ops/ms    |
| Complex  | 1.517 ops/ms | 0.997 ops/ms       | 0.902 ops/ms   | 0.089 ops/ms |
| Insane   | 0.107 ops/ms | 0.105 ops/ms       | 0.089 ops/ms   | 0.003 ops/ms |

Turning on `warnings(true)` and `duplicateKeys(DuplicateKeys.ERROR)` costs more for the extra key tracking and scalar checks. Every mode runs many times faster than SnakeYAML.

The numbers above validate on the parsing thread. If you parse one large document at a time, `ParseOptions.builder().parallelValidation(true)` moves validation onto a second core so it overlaps the parse, reaching within a few percent of lenient past `DEFAULT_PARALLEL_THRESHOLD` (100 KB); below that it stays sequential, since the thread handoff costs more than the check itself.

*Simple: flat key/value. Medium: nested sections. Complex: 218 KB, ~9k lines. Insane: 1.4 MB stress test with anchors, flow collections, and block scalars.*

---

### Allocation (bytes per operation, lower is better)

| Workload | LSYAML Lenient     | SnakeYAML   | Reduction     |
| -------- | ---------- | ----------- | ------------- |
| Simple   | 1.6 KB/op  | 13.9 KB/op  | **~89% less** |
| Medium   | 15 KB/op   | 80 KB/op    | **~81% less** |
| Complex  | 4.4 MB/op  | 23 MB/op    | **~81% less** |
| Insane   | 55 MB/op   | 322 MB/op   | **~83% less** |

---

> LSYAML consistently allocates far less memory and scales better under heavy
> workloads, reaching up to **~27× higher throughput** than SnakeYAML while
> preserving comments, blank lines, and formatting that SnakeYAML discards.

Full benchmark source: https://github.com/vansencool/LSYAML-Benchmark

---

## License

MIT License - see LICENSE file for details.
