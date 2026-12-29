# Third-party notices

The underlink mod jar contains these libraries, unmodified, each under its own licence.

| Library | Version | From | Licence |
|---|---|---|---|
| iroh (Kotlin binding, `computer.iroh:iroh`) | 2.0.0 | n0, https://github.com/n0-computer/iroh-ffi | MIT or Apache-2.0, at your choice |
| Kotlin standard library (`org.jetbrains.kotlin:kotlin-stdlib`) | 2.5.0 | JetBrains, https://github.com/JetBrains/kotlin | Apache-2.0 |
| kotlinx.coroutines (`org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm`) | 1.11.0 | JetBrains, https://github.com/Kotlin/kotlinx.coroutines | Apache-2.0 |

The iroh binding carries iroh itself as compiled native libraries, one for each of Windows
x86-64, Linux x86-64, Linux arm64 and macOS arm64. They are built by n0 from
https://github.com/n0-computer/iroh-ffi and include the Rust libraries iroh depends on, each
under its own open-source licence; that repository's `Cargo.lock` lists them.

The text of the Apache License 2.0 is in `licenses/Apache-2.0.txt` (in the jar:
`META-INF/underlink/Apache-2.0.txt`).
