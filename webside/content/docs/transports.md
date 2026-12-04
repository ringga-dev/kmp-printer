---
title: Transports
description: Network, USB, Serial, Bluetooth Classic, BLE, and virtual transport support by platform.
category: Core & Transports
order: 2
prev: /docs/getting-started
next: /docs/transport-support
---

## JVM Desktop

| Transport | JVM Support | Notes |
| --- | --- | --- |
| Network | Native TCP | Best stability for ESC/POS printers. |
| Raw USB | libusb | Falls back to serial devices and OS printer queues. |
| Serial | jSerialComm | Uses `COMx`, `/dev/tty*`, `/dev/rfcomm*`, or `/dev/cu.*`. |
| Bluetooth Classic | OS serial/queue | Windows COM, Linux rfcomm, macOS cu/tty or queue. |
| BLE | BlueZ/helper bridge | Linux uses `bluetoothctl`; Windows/macOS use helper binaries. |
| Virtual | Native | For preview and tests. |

## Android

Android supports Network, USB host, Bluetooth Classic, BLE, and Virtual. BLE now uses MTU negotiation, service discovery retry, write-result callbacks, and read/notify status where the printer exposes readable or notifiable characteristics.

## Web (JS & WasmJS)

Unified `webMain` targets support JS and WasmJS via WebUSB, WebSerial, and Web Bluetooth where browser APIs, HTTPS, and user gesture requirements permit.

For the platform matrix and best-effort caveats, see [Transport Support](/docs/transport-support).
