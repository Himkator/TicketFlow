$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
$ports = [ordered]@{catalog=28081; booking=28082; payment=28083; notification=28084}
New-Item -ItemType Directory -Force run | Out-Null
foreach ($service in $ports.Keys) {
    $port = $ports[$service]
    $listeners = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    if ($listeners | Where-Object { $_.Port -eq $port -and $_.Address.ToString() -in "127.0.0.1","0.0.0.0","::" }) {
        try {
            $role = Invoke-RestMethod "http://127.0.0.1:$port/ready" -TimeoutSec 5
        } catch {
            throw "Port $port is occupied but $service is not ready. Check IntelliJ Services before starting another copy."
        }
        if ($role -ne $service) { throw "Port $port is occupied by another service." }
        Write-Host "$service already running on $port. Skipping duplicate launch."
        continue
    }
    $jar = "$service/target/$service-1.0.jar"
    if (!(Test-Path $jar)) { throw "Build the root Maven project with package first." }
    $pidFile = "run/$service.pid"
    if (Test-Path $pidFile) {
        $old = Get-CimInstance Win32_Process -Filter "ProcessId = $(Get-Content $pidFile)"
        if ($old -and $old.CommandLine.Contains($jar)) { continue }
    }
    $proc = Start-Process java -ArgumentList "-Xmx160m -XX:ActiveProcessorCount=2 -jar $jar" -WindowStyle Hidden -RedirectStandardOutput "run/$service.log" -RedirectStandardError "run/$service.err" -PassThru
    Set-Content $pidFile $proc.Id
    Write-Host "Starting $service, PID $($proc.Id)"
}
foreach ($port in 28081..28084) {
    $deadline = (Get-Date).AddMinutes(3)
    do {
        try { $name = Invoke-RestMethod "http://127.0.0.1:$port/ready" -TimeoutSec 3; break }
        catch { if ((Get-Date) -gt $deadline) { throw "Check run/*.log for port $port" }; Start-Sleep 2 }
    } while ($true)
    Write-Host "$name ready on $port"
}
