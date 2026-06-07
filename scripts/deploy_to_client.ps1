param(
    [string]$TargetMods = "",
    [string]$JarPath = ""
)

$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $PSScriptRoot

if ([string]::IsNullOrWhiteSpace($TargetMods)) {
    $folderA = -join @([char]0x65B0, [char]0x5EFA, [char]0x6587, [char]0x4EF6, [char]0x5939)
    $folderB = -join @([char]0x65B0, [char]0x5305, [char]0x6D4B, [char]0x8BD5)
    $TargetMods = Join-Path ([Environment]::GetFolderPath("Desktop")) (Join-Path ($folderA + " (4)") (Join-Path $folderB ".minecraft\mods"))
}

$targetModsFull = [System.IO.Path]::GetFullPath($TargetMods)
$gameRootFull = [System.IO.Path]::GetFullPath((Split-Path -Parent $targetModsFull))

if (-not (Test-Path -LiteralPath $targetModsFull)) {
    New-Item -ItemType Directory -Path $targetModsFull -Force | Out-Null
}

function Resolve-BuiltJar {
    param([string]$ExplicitJarPath)

    if (-not [string]::IsNullOrWhiteSpace($ExplicitJarPath)) {
        $explicitFull = [System.IO.Path]::GetFullPath($ExplicitJarPath)
        if (-not (Test-Path -LiteralPath $explicitFull)) {
            throw "Jar not found: $explicitFull"
        }
        return $explicitFull
    }

    $libs = Join-Path $projectRoot "build\libs"
    $jars = Get-ChildItem -LiteralPath $libs -File -Filter "MMCEObserver-*.jar" |
        Where-Object { $_.Name -notlike "*-sources.jar" -and $_.Name -notlike "*-javadoc.jar" } |
        Sort-Object LastWriteTime -Descending
    if ($jars.Count -eq 0) {
        throw "No built MMCEObserver jar found under $libs. Run .\gradlew.bat clean build first."
    }
    return [System.IO.Path]::GetFullPath($jars[0].FullName)
}

function Get-ClientJavaProcess {
    Get-CimInstance Win32_Process |
        Where-Object {
            ($_.Name -eq "java.exe" -or $_.Name -eq "javaw.exe") -and
            $_.CommandLine -and
            ($_.CommandLine.IndexOf($gameRootFull, [System.StringComparison]::OrdinalIgnoreCase) -ge 0)
        }
}

$running = @(Get-ClientJavaProcess)
if ($running.Count -gt 0) {
    Write-Host "[MMCEObserver] Client Java process detected for $gameRootFull. Waiting for it to close..."
    while (@(Get-ClientJavaProcess).Count -gt 0) {
        Start-Sleep -Seconds 5
    }
}

$jarFull = Resolve-BuiltJar -ExplicitJarPath $JarPath

$oldJars = Get-ChildItem -LiteralPath $targetModsFull -File |
    Where-Object { $_.Name -like "MMCEObserver-*.jar" -or $_.Name -like "mmceobserver-*.jar" }

foreach ($old in $oldJars) {
    $oldFull = [System.IO.Path]::GetFullPath($old.FullName)
    if (-not $oldFull.StartsWith($targetModsFull, [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "Refusing to remove outside target mods directory: $oldFull"
    }
    Remove-Item -LiteralPath $oldFull -Force
    Write-Host "[MMCEObserver] Removed old jar: $($old.Name)"
}

$dest = Join-Path $targetModsFull ([System.IO.Path]::GetFileName($jarFull))
Copy-Item -LiteralPath $jarFull -Destination $dest -Force
Write-Host "[MMCEObserver] Deployed $([System.IO.Path]::GetFileName($jarFull)) to $targetModsFull"
