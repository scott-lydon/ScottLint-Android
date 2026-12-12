# ScottLint Android

A Detekt plugin for Kotlin adaptations of the custom rules in
[ScottLint](https://github.com/scott-lydon/ScottLint/tree/208fd75).

| Rule | Behavior |
| --- | --- |
| `CommentSize` | Allows at most two physical lines in a comment or consecutive line-comment group, with at most 100 characters per occupied source line. |
| `DeclarationNames` | Ports the forbidden name check and the adapter, factory, coordinator, and protocol naming conventions to Kotlin declarations. |
| `PrivateConstructors` | Ports the singleton constructor check. Classes with only private constructors are flagged, with enum, sealed, and annotation classes exempt. |
| `RecursiveNames` | Compares the longest contiguous part of names in the same lexical scope. The threshold is 50% for callers and callees and 75% otherwise. Kotlin overloads, overrides, JNI declarations, and test sources are excluded. |
| `SharedWebContracts` | Flags first-party URL literals with endpoint paths in production Kotlin. Use `AkinTransport` for shared HTTP requests. Configured asset paths and third-party URLs are allowed. |

Build the Detekt plugin with `./gradlew check jar` on JDK 17 or newer.
Add the JAR from `build/libs` to the consumer's `detektPlugins` configuration.
Use Detekt 1.23.6 and configure the `scottlint` rule set in the consumer's YAML.

The port covers the rules above. ScottLint's Swift-specific type layout, stored-property,
computed-property, extension, and call-stack rules remain unported. The singleton check
covers constructors. Kotlin `object` declarations have different construction semantics. Detekt separately covers Kotlin size and complexity. The shared-web rule
checks literal URLs and does not trace URL values built from variables across calls.
