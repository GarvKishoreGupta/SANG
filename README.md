<div align="center">

<img src="assets/sang-banner.svg" alt="SANG animated smart home banner" width="100%">

![STM32](https://img.shields.io/badge/STM32-F411CEU6-03234B?style=for-the-badge&logo=stmicroelectronics)
![Embedded C](https://img.shields.io/badge/Embedded-C-A8B9CC?style=for-the-badge&logo=c)
![IoT](https://img.shields.io/badge/IoT-Smart%20Home-087F8C?style=for-the-badge)
![HAL](https://img.shields.io/badge/Firmware-STM32%20HAL-334155?style=for-the-badge)

**IoT-based smart home automation | Embedded sensing · Bluetooth telemetry · Cloud analytics**

![Java](https://img.shields.io/badge/Backend-Java-ED8B00?style=for-the-badge)
![ThingSpeak](https://img.shields.io/badge/Cloud-ThingSpeak-087F8C?style=for-the-badge)
![Bluetooth](https://img.shields.io/badge/Connectivity-HC--05-2463EB?style=for-the-badge&logo=bluetooth)
![HTML](https://img.shields.io/badge/Dashboard-HTML%20%2F%20JS-E34F26?style=for-the-badge&logo=html5)

[Project demo](videos/MESP%20video.mp4) · [Technical report](docs/MESP%20Report.pdf) · [Build notes](docs/integrated-build-notes.md) · [Source files](#source-files) · [IoT dashboard](#iot-dashboard--cloud-integration)

</div>

## Overview

IoT-based smart-home automation and monitoring prototype built around the STM32F411CEU6 (Black Pill), with STM32 HAL C source snapshots for access control, OLED displays, and environmental monitoring.

The [project report](docs/MESP%20Report.pdf) describes the complete model: keypad door access, RFID garage access, temperature/humidity-based ventilation, MQ-2 alerts, PIR/LDR lighting, and HC-05 telemetry through a PC bridge, Java server, dashboard, and ThingSpeak. The [website component](website/) now includes the Java server, PowerShell serial bridge and browser dashboard. The published integrated firmware snapshot still requires UART telemetry integration to connect these layers.

## System architecture

<img src="assets/system-architecture.svg" alt="STM32 connected to access, sensing, lighting, actuation and telemetry subsystems" width="100%">

The diagram represents the reported prototype, rather than a verified wiring schematic.

## Interactive IoT simulator

Explore SANG without connecting physical hardware or configuring ThingSpeak.

[![Open dashboard](https://img.shields.io/badge/OPEN-IOT%20DASHBOARD-087F8C?style=for-the-badge)](https://garvkishoregupta.github.io/SANG/) · [Simulator source](docs/index.html)

The standalone [browser simulator](docs/index.html) uses the original dashboard layout with automatically changing synthetic temperature, humidity, access, fan and smoke states, trend charts and historical analytics. It does not send commands to real devices or use cloud credentials.

To run now, download `docs/index.html` and open it in a browser. To publish it, configure GitHub Pages under repository Settings → Pages → Deploy from a branch → main → /docs. The expected URL after successful deployment is `https://garvkishoregupta.github.io/SANG/`.

## IoT dashboard & cloud integration

<img src="assets/iot-architecture.svg" alt="IoT telemetry pipeline from STM32 through Bluetooth and Java to ThingSpeak and the web dashboard" width="100%">

The software stack receives Bluetooth serial telemetry through a Windows PC, validates incoming records, exposes live readings through HTTP/JSON, and uploads snapshots to ThingSpeak approximately every 20 seconds. The dashboard supports light and dark themes and displays current readings and historical analytics.

| Layer | Implementation |
| --- | --- |
| Edge device | STM32F411CEU6 and sensors |
| Wireless link | HC-05 Bluetooth Classic serial |
| Gateway | [PowerShell serial bridge](website/bridge/hc05-bridge.ps1) |
| Backend | [Java HTTP server](website/src/SmartHomeServer.java) |
| Cloud | ThingSpeak private channel |
| Frontend | [HTML/CSS/JavaScript dashboard](website/web/index.html) |

**Eight telemetry fields:** temperature, humidity, day/night, main door, garage door, smoke, fan and password-attempt result (not the password).

**Run locally:** JDK 17+, Windows Bluetooth serial COM port, and a configured ThingSpeak channel. See the [website setup guide](website/README.md). The dashboard is served at `http://localhost:8080`; no public deployment is claimed. Use private environment variables for credentials and rotate any keys previously published.

Website component contributed by Nyasha.

## Explore the subsystems

| Subsystem | Hardware | Function |
| :--- | :--- | :--- |
| 🔐 Door access | Keypad, SG90 | Password-based entry |
| 🚗 Garage access | RC522 RFID, servo | RFID-controlled access |
| 🌡️ Climate control | DHT22, PWM fan | Temperature and humidity monitoring, fan control |
| 🚨 Gas alerts | MQ-2, buzzer | Analog gas sensing and local alerts |
| 💡 Smart lighting | PIR, LDR | Motion and ambient-light sensing (reported) |
| 📡 Connectivity | HC-05 | Bluetooth telemetry (reported) |
| 🖥️ Local interface | OLED | Sensor readings and status feedback |

## Subsystems in motion

<img src="assets/subsystem-motion.svg" alt="Animated conceptual signal flows for access, climate, gas and lighting" width="100%">

*Illustrative firmware behavior, not recorded hardware footage.*

## Hardware interfaces and peripheral mapping

<img src="assets/pin-map.svg" alt="Integrated firmware STM32 pin assignments and communication protocols" width="100%">

For configuration and wiring details, see the [integrated build notes](docs/integrated-build-notes.md).

The website directory now provides the PC bridge, Java server and dashboard for the HC-05 / ThingSpeak telemetry path. UART telemetry is not implemented in the available integrated snapshot.

## Project showcase

<div align="center">

[![Watch demo](https://img.shields.io/badge/WATCH-PROJECT%20DEMO-087F8C?style=for-the-badge&logo=youtube)](videos/MESP%20video.mp4)
[![Read report](https://img.shields.io/badge/READ-TECHNICAL%20REPORT-334155?style=for-the-badge)](docs/MESP%20Report.pdf)

</div>

## Experimental firmware v2

[Explore the v2 firmware](firmware/v2/) — a separate STM32 HAL derivative with USART2 telemetry (PA2 TX, 9600 baud), portable fan-control and telemetry encoding modules, and host-side boundary tests. The original source snapshots remain unchanged.

[Source checks](https://github.com/GarvKishoreGupta/SANG/actions/workflows/checks.yml) compile the Java backend and exercise portable C logic. They do not build the complete STM32 firmware or validate hardware. See the [v2 setup and reliability roadmap](firmware/v2/README.md).

## Source files

The [native C source directory](firmware/original/) contains the five original application snapshots with `.c` extensions for editor support and accurate GitHub language detection. The root TXT archives are retained for reference; compile only one application at a time.

| File | Scope |
| --- | --- |
| [alpha code.txt](alpha%20code.txt) | Integrated application containing keypad/password access, RFID, servo control, MQ-2 sensing, DHT22 sensing, fan control, and OLED output. |
| [RFID and SERVO and OLED.txt](RFID%20and%20SERVO%20and%20OLED.txt) | RC522 RFID reader, garage servo control, and OLED status display. |
| [MQ-2 + OLED + PASSIVE BUZZER.txt](MQ-2%20%2B%20OLED%20%2B%20PASSIVE%20BUZZER.txt) | MQ-2 analog sensing with OLED output and a passive buzzer. |
| [DHT22 WITH FAN AND OLED WORKING WITH DIFFERENT FAN SPEEDS(1).txt](DHT22%20WITH%20FAN%20AND%20OLED%20WORKING%20WITH%20DIFFERENT%20FAN%20SPEEDS%281%29.txt) | Standalone DHT22 readings, OLED display, and four-state PWM fan control. |
| [KEYPAD WITH PASSWORD WITH MOTOR WORKING(2).txt](KEYPAD%20WITH%20PASSWORD%20WITH%20MOTOR%20WORKING%282%29.txt) | Standalone keypad password entry, OLED feedback, and SG90 door-servo control. |

The uploaded source files are preserved byte-for-byte with their original filenames. Each is a separate application snapshot; do not compile their `main()` functions together.

## Report and demonstration

- [MESP project report (PDF)](docs/MESP%20Report.pdf): methodology, hardware, system behavior, reported results, limitations, and future work. Uploaded without content changes; its filename is simplified for the repository.
- [Integrated build notes](docs/integrated-build-notes.md): source-specific pin map, project recovery steps, UART limitations, and pending validation.
- [Standalone module guide](docs/standalone-modules.md): wiring, control thresholds, keypad operation, and setup.
- [Project demonstration video (MP4)](videos/MESP%20video.mp4): uploaded project recording (18.6 MB). See the [video guide](videos/README.md) for viewing and download links.

The report's integrated-system results are the authors' reported observations; they were not independently reproduced during this repository update. In particular, the report describes retaining the previous fan setting on a failed sensor read, while the standalone DHT22 example switches the fan off.

## Build and validation

These snapshots require the matching STM32 project, HAL/device support files, startup code, linker configuration, and correct board wiring. A complete reproducible IDE project is not included here. No build, simulation, website execution, cloud connectivity or end-to-end hardware test was performed during this documentation update.

Pin assignments and configuration values must be taken from the particular source being used. The integrated application and standalone examples may use different settings. Sensor thresholds and servo endpoints need validation for the connected hardware.

## Repository history

The earlier `ash.txt`, `gar.txt`, `nya.txt`, and four `week2_*.png` files were removed from the current tree at the owner's request. They remain available in Git history.
