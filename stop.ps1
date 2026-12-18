Set-Location $PSScriptRoot
foreach ($service in "catalog","booking","payment","notification") {
    $file = "run/$service.pid"
    if (Test-Path $file) {
        $process = Get-CimInstance Win32_Process -Filter "ProcessId = $(Get-Content $file)"
        if ($process -and $process.CommandLine.Contains("$service/target/$service-1.0.jar")) {
            # Oracle javapath may launch a second java.exe for the actual JVM.
            $children = Get-CimInstance Win32_Process -Filter "ParentProcessId = $($process.ProcessId)"
            foreach ($child in $children) {
                if ($child.Name -eq "java.exe" -and $child.CommandLine.Contains("$service/target/$service-1.0.jar")) {
                    Stop-Process -Id $child.ProcessId
                }
            }
            Stop-Process -Id $process.ProcessId -ErrorAction SilentlyContinue
        }
    }
}

