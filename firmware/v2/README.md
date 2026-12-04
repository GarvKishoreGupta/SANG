# SANG v2 — experimental firmware

This is a separate, unvalidated derivative of the original integrated snapshot. Copy main.c, sang_logic.c and sang_logic.h into a matching STM32CubeIDE project; exclude the original main. Enable HAL UART support. USART2 uses PA2 TX / PA3 reserved RX, AF7, 9600 baud, 8N1, transmit only. Connect PA2 to HC-05 RX with compatible logic levels and common ground; verify module power requirements and baud rate. No remote commands are accepted.

Telemetry is sent about every two seconds when the main loop is responsive. Password results (never PINs) are retained for 30 seconds; multiple events can overwrite one another. Failed DHT reads omit temperature/humidity, so the backend may retain stale readings. The fan retains its previous setting. UART transmission is bounded but blocking. No hardware build or test is claimed.

## Host tests

```sh
cc -std=c11 -Wall -Wextra -Werror sang_logic.c tests/test_logic.c -o test_logic
./test_logic
```

## Remaining reliability work

- Split OLED, RFID, DHT22, keypad and actuator drivers after obtaining the complete CubeIDE project.
- Replace keypad release waits with debounced edge detection, and buzzer delays with timer-driven output. Bound SPI waits and distinguish ADC failure from a genuine low reading.
- FreeRTOS migration: single hardware owner per peripheral; queue sensor snapshots to telemetry; protect shared state; verify DHT timing under preemption. Use task notifications for events and periodic delays for sensing.
- Add IWDG only after measuring worst-case loop latency; feed it from a health supervisor, not blindly from a timer. Define safe reset outputs and verify brownout behavior.
- Validate UART on a logic analyzer, sensor failure behavior, reconnect handling, and end-to-end cloud updates. The gas alarm is a prototype, not certified safety equipment.
