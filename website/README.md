# STM32 + HC-05 Smart Home Dashboard

The data path is **STM32 → HC-05 → paired Windows PC Bluetooth serial COM port → Java server → ThingSpeak → dashboard**. The Java server serves the website at `http://localhost:8080` and reads back the ThingSpeak channel for its displayed readings and analysis. Keep the PC and the two terminal windows running. The HC-05 is a Bluetooth serial device, so a browser alone cannot forward its data to ThingSpeak.

## 1. ThingSpeak setup

Create one **private** channel with these eight fields, in exactly this order:

| Field | Name | Sent value |
| --- | --- | --- |
| 1 | Temperature | Celsius, e.g. `27.5` |
| 2 | Humidity | Percent, e.g. `62` |
| 3 | Day/Night | `1` day, `0` night |
| 4 | Main Door | `1` unlocked, `0` locked |
| 5 | Garage Door | `1` open, `0` closed |
| 6 | Smoke | `1` detected, `0` clear |
| 7 | Fan | `1` on, `0` off |
| 8 | Password Attempt | `0` none, `1` accepted, `2` rejected |

Find the **Channel ID**, **Write API Key**, and **Read API Key** on the channel's API Keys tab. Do not publish either key or the actual door password. Field 8 records the result of checking the password on the STM32, never the password itself.

**Security:** Rotate any previously published ThingSpeak API keys and replace any previously shared ingest token. Removing credentials from this file does not remove them from Git history. Use the same newly generated local token in both terminals; never commit real credentials.

## 2. Start Java (PowerShell on Windows)

Install JDK 17 or newer. Open PowerShell in this folder and run:

```powershell
$env:THINGSPEAK_CHANNEL_ID = 'your-channel-id'
$env:THINGSPEAK_WRITE_KEY = 'your-write-api-key'
$env:THINGSPEAK_READ_KEY = 'your-read-api-key'
$env:INGEST_TOKEN = 'choose-a-long-random-local-token'
javac --add-modules jdk.httpserver -d out src/SmartHomeServer.java
java --add-modules jdk.httpserver -cp out SmartHomeServer
```

Open `http://localhost:8080` on this PC. The dashboard shows an empty state until ThingSpeak receives data. The server binds to `127.0.0.1` by default, so this URL is for the same computer only. For a phone on the same Wi-Fi, deliberately set `DASHBOARD_BIND=0.0.0.0` **only after adding authentication/restricting network access**; the example has no viewer login. Do not expose port 8080 to the internet.

## 3. Connect HC-05 to the PC

Disconnect your serial-terminal app from the HC-05. Pair the **PC** with the HC-05 in Windows Bluetooth settings. In **Device Manager → Ports (COM & LPT)**, find the HC-05 **outgoing** serial port, e.g. `COM7`. Set `$env:INGEST_TOKEN` in this second PowerShell window to the same token, then run:

```powershell
$env:INGEST_TOKEN = 'choose-a-long-random-local-token'
.\bridge\hc05-bridge.ps1 -PortName COM7 -BaudRate 9600
```

Use the baud rate of your HC-05 data UART (not necessarily its AT-command baud rate). The bridge reconnects after disconnects. Only one serial client can normally hold that COM port at a time. If Windows does not create an outgoing port, use a Bluetooth serial adapter/PC with classic Bluetooth SPP support.

## 4. STM32 serial output format

Send newline-terminated UTF-8/ASCII records from the STM32 to the HC-05, for example once every 1–5 seconds:

```text
TEMP=27.5,HUM=62,LIGHT=DAY,DOOR=LOCKED,GARAGE=CLOSED,SMOKE=CLEAR,FAN=ON,PASS=NONE
```

Accepted aliases: `TEMPERATURE`, `HUMIDITY`, `DAYNIGHT`, `MAIN_DOOR`, `GARAGE_DOOR`, `SMOKE_DETECTOR`, `PASSWORD_RESULT`. `:` also works in place of `=`; fields can arrive on separate lines and the server keeps the last values received. Numerical flags also work. `PASS` must be `NONE`, `ACCEPTED`, or `REJECTED` (or `0`, `1`, `2`); **never send a PIN/password in telemetry**. Unknown fields and invalid values are ignored. If your firmware currently sends human-readable sentences, adjust its UART print statements to this format or adapt `parseLine` in `SmartHomeServer.java`.

The PC forwards each serial line to the local Java endpoint. Java combines updates and posts the latest snapshot about every 20 seconds, satisfying the 15-second minimum update interval on free ThingSpeak accounts. A new password attempt should stay as a result value for at least one upload interval or be latched by firmware; short pulses may be missed. If multiple smoke changes occur in an interval, only the final state is stored.

## Testing without hardware

With Java running, send a sample from a second PowerShell window (same token):

```powershell
$env:INGEST_TOKEN = 'choose-a-long-random-local-token'
$headers = @{ 'X-Ingest-Token' = $env:INGEST_TOKEN }
Invoke-RestMethod -Uri 'http://localhost:8080/api/ingest' -Method Post -Headers $headers -ContentType 'text/plain' -Body 'TEMP=27.5,HUM=62,LIGHT=DAY,DOOR=LOCKED,GARAGE=CLOSED,SMOKE=CLEAR,FAN=ON,PASS=NONE'
```

Wait approximately 20 seconds and refresh the dashboard. The backend logs the ThingSpeak entry ID on successful writes. `GET /api/dashboard` returns the last 60 ThingSpeak points, latest state, average temperature and humidity, and number of smoke-positive samples. These are sample-based analytics, not a count of distinct smoke incidents. The website refreshes every 15 seconds.

If the dashboard stays empty: check Java logs, confirm that the channel field names and keys match, verify that `THINGSPEAK_CHANNEL_ID` is the number, verify the paired COM port and baud rate, and ensure the phone serial app is disconnected. The browser never receives the ThingSpeak keys.
