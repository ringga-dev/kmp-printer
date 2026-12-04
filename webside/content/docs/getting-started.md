---
title: Getting Started
description: Install KmpPrinter, choose a transport, and print the first ESC/POS receipt.
category: Getting Started
order: 1
next: /docs/transports
---

## Install

```kotlin
// settings.gradle.kts
repositories {
    google()
    mavenCentral()
    maven { url = uri("https://raw.githubusercontent.com/ringga-dev/kmp-printer/maven-repo") }
    // Optional dev snapshot channel (`3.0.0-SNAPSHOT`)
    maven { url = uri("https://raw.githubusercontent.com/ringga-dev/kmp-printer/maven-repo-dev") }
}
```

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            // All-in-one Umbrella (includes ESC/POS, TSPL, CPCL, StarPRNT + Compose UI)
            implementation("io.github.ringga-dev:kmp_printer:3.0.0")

            // Or install individual modules (each pulls kmp_printer-core automatically)
            // implementation("io.github.ringga-dev:kmp_printer-esc_pos:3.0.0")
            // implementation("io.github.ringga-dev:kmp_printer-cpcl:3.0.0")
            // implementation("io.github.ringga-dev:kmp_printer-starprnt:3.0.0")
            // implementation("io.github.ringga-dev:kmp_printer-ui:3.0.0")

            // Latest dev channel snapshot: replace version with `3.0.0-SNAPSHOT`
        }
    }
}
```

## First Print

```kotlin
import ngga.ring.printer.KmpPrinter
import ngga.ring.printer.model.NetworkPrinterConfig

val printer = KmpPrinter()
val config = NetworkPrinterConfig(
    name = "Receipt Printer",
    host = "192.168.1.50",
    port = 9100
)

printer.print(config) {
    initialize()
    alignCenter()
    bold(true)
    line("KMP PRINTER")
    bold(false)
    divider()
    line("Network print ready")
    feed(3)
    cut()
}.collect { status ->
    println(status)
}
```

## Logging

```kotlin
printer.setLogger { event ->
    println("${event.level}/${event.tag}: ${event.message}")
}
```

## Status Query

```kotlin
val status = printer.queryStatus()
if (!status.isStatusSupported) {
    println(status.message)
}
```

Status depends on printer firmware and transport readback support.
