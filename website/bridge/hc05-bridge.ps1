param(
    [Parameter(Mandatory = $true)][string]$PortName,
    [int]$BaudRate = 9600,
    [string]$ServerUrl = 'http://127.0.0.1:8080/api/ingest'
)

if (-not $env:INGEST_TOKEN) { throw 'Set INGEST_TOKEN to the same value as the Java server.' }

while ($true) {
    $serial = $null
    try {
        $serial = [System.IO.Ports.SerialPort]::new($PortName, $BaudRate, 'None', 8, 'One')
        $serial.NewLine = "`n"
        $serial.ReadTimeout = 3000
        $serial.Open()
        Write-Host "Connected to $PortName at $BaudRate baud"
        while ($serial.IsOpen) {
            try {
                $line = $serial.ReadLine().Trim()
                if (-not $line) { continue }
                # The STM32 also prints headings, ADC diagnostics, motion and device-health lines.
                # Only forward fields used by the eight-field ThingSpeak channel.
                if ($line -notmatch '^\s*(?:TEMP|TEMPERATURE|HUM|HUMIDITY|LIGHT|LIGHT LEVEL|DAYNIGHT|DOOR|MAIN DOOR|GARAGE|GARAGE DOOR|SMOKE|SMOKE STATUS|FAN|FAN SPEED|PASS|PASSWORD RESULT|PASSWORD ATTEMPT)\s*[:=]') {
                    continue
                }
                $headers = @{ 'X-Ingest-Token' = $env:INGEST_TOKEN }
                try {
                    Invoke-RestMethod -Uri $ServerUrl -Method Post -Headers $headers -ContentType 'text/plain; charset=utf-8' -Body $line -TimeoutSec 5 | Out-Null
                    Write-Host "Forwarded: $line"
                } catch {
                    $status = $null
                    if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode }
                    if ($status -eq 422) {
                        Write-Warning "Server did not recognize this line: $line"
                        continue
                    }
                    throw
                }
            } catch [System.TimeoutException] {
                continue
            }
        }
    } catch {
        Write-Warning "Serial/server connection error: $($_.Exception.Message); retrying in 3 seconds"
    } finally {
        if ($serial) { $serial.Close(); $serial.Dispose() }
    }
    Start-Sleep -Seconds 3
}
