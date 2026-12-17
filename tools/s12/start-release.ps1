$ErrorActionPreference = 'Stop'
$jar = Join-Path $PSScriptRoot 'club-activity.jar'
if (-not (Test-Path $jar)) { throw 'club-activity.jar must be beside this script.' }
if (-not (Test-NetConnection 127.0.0.1 -Port 3306 -InformationLevel Quiet)) { throw 'MySQL port 3306 unavailable. Start MySQL80 in Administrator PowerShell.' }
if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) { throw 'Port 8080 already in use. Stop the previous backend first.' }
$key = [Environment]::GetEnvironmentVariable('ACTIVITY_CODE_KEY','User')
if ([string]::IsNullOrWhiteSpace($key)) { throw 'Original ACTIVITY_CODE_KEY missing. Recover it; do not generate a replacement for existing encrypted activities.' }
try { if ([Convert]::FromBase64String($key).Length -ne 32) { throw 'Invalid key length' } } catch { throw 'ACTIVITY_CODE_KEY must be a Base64-encoded 32-byte key.' }
$pw = Read-Host 'club_app database password' -AsSecureString
$names = @('DB_PASSWORD','ACTIVITY_CODE_KEY','SPRING_DATASOURCE_PASSWORD','S11_ISOLATED','S11_EXPECTED_DATABASE')
$previous = @{}
foreach ($n in $names) { $previous[$n] = [Environment]::GetEnvironmentVariable($n,'Process') }
try {
    $env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $pw).Password
    $env:SPRING_DATASOURCE_PASSWORD = $env:DB_PASSWORD
    $env:ACTIVITY_CODE_KEY = $key
    Remove-Item Env:S11_ISOLATED,Env:S11_EXPECTED_DATABASE -ErrorAction SilentlyContinue
    & java '-Duser.timezone=Asia/Shanghai' -jar $jar '--server.address=127.0.0.1' '--server.port=8080' '--spring.datasource.username=club_app' '--spring.datasource.url=jdbc:mysql://127.0.0.1:3306/club_activity?serverTimezone=Asia/Shanghai&characterEncoding=UTF-8' '--spring.sql.init.mode=never'
    if ($LASTEXITCODE -ne 0) { throw "Java exited with code $LASTEXITCODE" }
} finally {
    foreach ($n in $names) { [Environment]::SetEnvironmentVariable($n,$previous[$n],'Process') }
    Remove-Variable pw,key -ErrorAction SilentlyContinue
}
