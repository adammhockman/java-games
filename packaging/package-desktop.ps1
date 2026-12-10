param(
    [Parameter(Mandatory)][string]$JdkHome,
    [Parameter(Mandatory)][string]$InputDir,
    [Parameter(Mandatory)][string]$MainJar,
    [Parameter(Mandatory)][string]$MainClass,
    [Parameter(Mandatory)][string]$Destination,
    [ValidateSet('true', 'false')][string]$DesktopShortcut = 'true'
)

$ErrorActionPreference = 'Stop'
$appName = 'Java Games'
$icon = Join-Path $PSScriptRoot 'java-games.ico'
$jpackage = Join-Path $JdkHome 'bin/jpackage.exe'
$outputRoot = (New-Item -ItemType Directory -Path $Destination -Force).FullName
$image = Join-Path $outputRoot $appName
$launcher = Join-Path $image "$appName.exe"
$previous = Join-Path $outputRoot '.java-games-previous'
$staging = (New-Item -ItemType Directory -Path (Join-Path $outputRoot ('.java-games-' + [guid]::NewGuid()))).FullName
foreach ($directory in @($image, $previous, $staging)) {
    if ([IO.Path]::GetDirectoryName([IO.Path]::GetFullPath($directory)) -ne $outputRoot) {
        throw "Image path outside the packaging output directory: $directory"
    }
}

# jpackage requires a new destination. Build beside the current image so a
# packaging error (or a running copy of the app) leaves the old launcher usable.
try {
    if ((Test-Path -LiteralPath $previous) -and !(Test-Path -LiteralPath $image)) {
        [IO.Directory]::Move($previous, $image)
    }
    & $jpackage --type app-image --name $appName --dest $staging --input $InputDir `
        --main-jar $MainJar --main-class $MainClass --icon $icon `
        --add-modules 'java.desktop,java.management'
    $stagedImage = Join-Path $staging $appName
    if ($LASTEXITCODE -ne 0 -or !(Test-Path -LiteralPath (Join-Path $stagedImage "$appName.exe"))) {
        throw "jpackage failed to build the dashboard (exit $LASTEXITCODE)."
    }
    if (Test-Path -LiteralPath $previous) {
        Remove-Item -LiteralPath $previous -Recurse -Force
    }
    if (Test-Path -LiteralPath $image) {
        try { [IO.Directory]::Move($image, $previous) }
        catch { throw "Could not replace the old image. Close Java Games and retry. $($_.Exception.Message)" }
    }
    try { [IO.Directory]::Move($stagedImage, $image) }
    catch {
        if (Test-Path -LiteralPath $previous) { [IO.Directory]::Move($previous, $image) }
        throw
    }
    if (Test-Path -LiteralPath $previous) {
        Remove-Item -LiteralPath $previous -Recurse -Force
    }
} finally {
    Remove-Item -LiteralPath $staging -Recurse -Force
}
Write-Output "Packaged $launcher"

if ($DesktopShortcut -eq 'true') {
    $desktop = [Environment]::GetFolderPath([Environment+SpecialFolder]::DesktopDirectory)
    if (![IO.Directory]::Exists($desktop)) { throw "Windows Desktop folder is unavailable: $desktop" }
    $shortcutPath = Join-Path $desktop "$appName.lnk"
    $shell = New-Object -ComObject WScript.Shell
    $shortcut = $shell.CreateShortcut($shortcutPath)
    $shortcut.TargetPath = $launcher
    $shortcut.Arguments = ''
    $shortcut.WorkingDirectory = $image
    $shortcut.IconLocation = "$launcher,0"
    $shortcut.Description = 'Open the Java Games dashboard'
    $shortcut.Save()
    Write-Output "Desktop shortcut: $shortcutPath"
}
