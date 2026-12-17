param([string]$Out = 'D:\ClubActivityRelease\v1.0.0')
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$destination = [IO.Path]::GetFullPath($Out)
if ($destination.StartsWith($root + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase) -or $destination -eq $root) { throw 'Choose an output directory outside the Git project.' }
if (Test-Path $destination) { throw "Output already exists: $destination. Use a new directory; existing output is not overwritten." }
function Run-Checked([string]$exe, [string[]]$arguments) {
    & $exe @arguments
    if ($LASTEXITCODE -ne 0) { throw "$exe failed (exit $LASTEXITCODE)" }
}
$security = Join-Path $root 'backend\src\main\java\com\campus\club\config\SecurityConfig.java'
if (-not (Select-String -Path $security -SimpleMatch 'S12: public SPA shell/static assets only' -Quiet)) { throw 'Run tools/s12/apply_spa.py first.' }
Push-Location (Join-Path $root 'frontend')
try {
    Run-Checked 'npm.cmd' @('ci')
    Run-Checked 'npm.cmd' @('run','build')
    if (-not (Test-Path 'dist\index.html')) { throw 'Missing Vue build output.' }
} finally { Pop-Location }
Push-Location (Join-Path $root 'backend')
try {
    # Tests must be run independently against the isolated S11 database before packaging.
    Run-Checked 'mvn.cmd' @('clean','compile')
    $static = Join-Path (Get-Location).Path 'target\classes\static'
    New-Item -ItemType Directory -Force -Path $static | Out-Null
    Copy-Item (Join-Path $root 'frontend\dist\*') -Destination $static -Recurse -Force
    Run-Checked 'mvn.cmd' @('-DskipTests','package')
    $jars = @(Get-ChildItem 'target' -File -Filter '*.jar' | Where-Object { $_.Name -notmatch '(-sources|-javadoc|-plain|-tests)\.jar$' })
    if ($jars.Count -ne 1) { throw 'Expected exactly one executable application JAR.' }
    $entries = & jar tf $jars[0].FullName
    if ($LASTEXITCODE -ne 0 -or $entries -notcontains 'BOOT-INF/classes/static/index.html' -or -not ($entries -match '^BOOT-INF/classes/static/assets/.+\.js$') -or -not ($entries -match '^BOOT-INF/lib/')) { throw 'JAR missing application libraries or Vue static assets.' }
    New-Item -ItemType Directory -Path $destination -Force | Out-Null
    Copy-Item $jars[0].FullName (Join-Path $destination 'club-activity.jar')
} finally { Pop-Location }
Copy-Item (Join-Path $PSScriptRoot 'start-release.ps1') $destination
Copy-Item (Join-Path $PSScriptRoot 'smoke_release.py') $destination
Copy-Item (Join-Path $root 'README-S12.md') $destination
$fixtures = Join-Path $root 'tools\s11\fixtures'
if (-not (Test-Path $fixtures)) { throw 'Missing S11 database fixture scripts.' }
Copy-Item $fixtures (Join-Path $destination 'database') -Recurse
Get-FileHash (Join-Path $destination 'club-activity.jar') -Algorithm SHA256 | Format-List
Write-Host "Release assembled at $destination. Run release smoke and regression tests before tagging v1.0.0."
