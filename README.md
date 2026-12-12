# ScottLint Android

ScottLint Android adapts the 16 custom checks in the
[ScottLint Swift fork](https://github.com/scott-lydon/ScottLint/tree/208fd75a5cd236f7d3b86a3e0caf87c63ca9f705)
to Kotlin and adds a two-line comment convention. It runs as a Detekt 1.23.6 plugin on JDK 17 or newer.

## Install

1. Download `scottlint-android-0.2.0.jar` from the [release](https://github.com/scott-lydon/ScottLint-Android/releases/tag/v0.2.0).
2. Add the JAR to Detekt in the modules you want to analyze.

   ```kotlin
   dependencies {
       detektPlugins(files(rootProject.file("tools/scottlint-android-0.2.0.jar")))
   }
   ```

3. Merge the [ScottLint configuration](config/detekt.yml) into your Detekt YAML. Set `ownedHosts`
   and `ownedBaseExpressions` for your app, then run `./gradlew detekt`. A build can enable or
   set severity for each rule independently.

## Rule mapping

| ScottLint Swift rule | Android rule and behavior |
| --- | --- |
| `forbidden_var` | `DeclarationNames` flags a variable named `forbidden`. |
| `swiftlint_dev_avoid_adapter` | `DeclarationNames` flags Adapter or Adaptor in interface names. |
| `swiftlint_dev_avoid_factory` | `DeclarationNames` flags Factory in type names and Build prefixes on variables. |
| `swiftlint_dev_computed_property` | `ComputedProperty` suggests a property for a parameterless method with an explicit value type. Overrides, suspend functions, and framework entry points are exempt. |
| `swiftlint_dev_fbm_web_calls` | `SharedWebContracts` checks first-party literal URLs, aliases, interpolation, concatenation, and supported URL builders. Ktor and Retrofit checks are opt-in for first-party modules. |
| `swiftlint_dev_file_length` | `FileLengthWarning` and `FileLength` default to the 150-line warning and 200-line error. Top-level extension declarations can be excluded. |
| `swiftlint_dev_lower_stack_traces_in_extensions` | `ReceiverExtension` suggests moving a sequence of accesses on one parameter or local receiver into a Kotlin extension. |
| `swiftlint_dev_more_than_one_stored_property` | `StoredProperties` counts constructor and backing properties. Kotlin value types and configured framework types are exempt. |
| `swiftlint_dev_no_coordinator` | `DeclarationNames` flags Coordinator in types or as a variable prefix. |
| `swiftlint_dev_no_model_in_names` | `ModelName` checks for a Model suffix on derived types, with Android framework and serialization exemptions. |
| `swiftlint_dev_no_protocol_in_protocol` | `DeclarationNames` flags Protocol in interface names. |
| `swiftlint_dev_no_singletons` | `PrivateConstructors` checks classes with only private constructors. `MutableSingleton` flags mutable properties on named Kotlin objects and companions. |
| `swiftlint_dev_one_definition_per_file` | `OneTypePerFile` checks top-level types. Kotlin interface inheritance provides the composition exception. |
| `swiftlint_dev_one_property_per_protocol` | `SingleInterfaceMember` counts directly declared interface callables. |
| `swiftlint_dev_recursive_names` | `RecursiveNames` applies the 50% and 75% contiguous-name thresholds within a Kotlin lexical scope. Overloads, overrides, and JNI declarations are exempt. |
| `swiftlint_dev_shallow_stack_preference` | `ShallowCallStack` reports same-class ViewModel call chains deeper than three edges. |
| Android comment convention | `CommentSize` applies a two-line cap to each comment or consecutive group and a 100-character cap to each occupied source line. |

The call and URL checks are source based. They resolve supported expressions in the same file.
They cannot identify arbitrary runtime URLs, inherited or cross-file call chains, or route
ownership inferred from dependency injection. Ktor and Retrofit relative paths should be
enabled only where the declarations represent first-party endpoints.

## Build

Run `./gradlew check jar` to run the rule tests and build the plugin, or
`./gradlew publishToMavenLocal` to install it locally for Gradle consumers.
