[CmdletBinding()]
param(
    [string]$MySqlHome = (Join-Path $PSScriptRoot '..\..\work\mysql-8.4.8-winx64'),
    [string]$DataDirectory,
    [string]$Jar = (Join-Path $PSScriptRoot 'pathology-lab.jar'),
    [int]$DatabasePort = 33317,
    [int]$AppPort = 8080
)
# Runs an isolated MySQL instance. It never connects to an existing MySQL service.
$ErrorActionPreference = 'Stop'
$MySqlHome = (Resolve-Path -LiteralPath $MySqlHome).Path
if (!$DataDirectory) {
    $workArea = Join-Path $PSScriptRoot '..\..\work'
    if (Test-Path (Join-Path $workArea 'mysql-8.4.8-winx64')) {
        $DataDirectory = Join-Path $workArea 'pathology-demo'
    } else {
        $DataDirectory = Join-Path $PSScriptRoot '.demo-data'
    }
}
$server = Join-Path $MySqlHome 'bin\mysqld.exe'
$client = Join-Path $MySqlHome 'bin\mysql.exe'
if (!(Test-Path -LiteralPath $Jar)) { throw "Missing application JAR: $Jar" }
Get-Command java -ErrorAction Stop | Out-Null
foreach ($port in @($DatabasePort, $AppPort)) {
    $probe = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, $port)
    try { $probe.Start() } catch { throw "Port $port is busy. Choose a free -DatabasePort and -AppPort." }
    finally { $probe.Stop() }
}
$DataDirectory = [IO.Path]::GetFullPath($DataDirectory)
$marker = Join-Path $DataDirectory 'pathology-demo.marker'
if ((Test-Path $DataDirectory) -and !(Test-Path $marker)) {
    throw 'Choose a new directory or one created by this demo launcher.'
}
[IO.Directory]::CreateDirectory($DataDirectory) | Out-Null
[IO.File]::WriteAllText($marker, 'Equilym pathology local demo')
$dbFiles = Join-Path $DataDirectory 'mysql-data'
if (!(Test-Path (Join-Path $dbFiles 'mysql'))) {
    & $server --no-defaults "--basedir=$MySqlHome" "--datadir=$dbFiles" --initialize-insecure
    if ($LASTEXITCODE) { throw 'MySQL initialization failed. See the MySQL data directory log.' }
}
# Fresh credentials are generated for this private demo instance each launch.
$rootSecret = [guid]::NewGuid().ToString('N')
$appSecret = [guid]::NewGuid().ToString('N')
$bootstrap = Join-Path $DataDirectory 'bootstrap.sql'
$sql = @"
ALTER USER 'root'@'localhost' IDENTIFIED BY '$rootSecret';
CREATE DATABASE IF NOT EXISTS pathology_lab;
CREATE USER IF NOT EXISTS 'pathology_demo'@'127.0.0.1' IDENTIFIED BY '$appSecret';
ALTER USER 'pathology_demo'@'127.0.0.1' IDENTIFIED BY '$appSecret';
GRANT ALL PRIVILEGES ON pathology_lab.* TO 'pathology_demo'@'127.0.0.1';
"@
[IO.File]::WriteAllText($bootstrap, $sql)
$dbProcess = $null
$previous = @{}
foreach ($name in @('MYSQL_PWD','DB_URL','DB_USER','DB_PASSWORD','SERVER_PORT','SERVER_ADDRESS')) {
    $previous[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
}
try {
    $arguments = @('--no-defaults', ('--basedir="{0}"' -f $MySqlHome), ('--datadir="{0}"' -f $dbFiles),
        ('--init-file="{0}"' -f $bootstrap), '--bind-address=127.0.0.1', "--port=$DatabasePort",
        '--mysqlx=OFF', '--skip-name-resolve', '--console')
    $dbProcess = Start-Process -FilePath $server -ArgumentList $arguments -WindowStyle Hidden -PassThru -RedirectStandardError (Join-Path $DataDirectory 'mysql.log')
    $env:MYSQL_PWD = $appSecret
    $ready = $false
    for ($attempt = 0; $attempt -lt 45; $attempt++) {
        if ($dbProcess.HasExited) { throw "MySQL stopped. See $DataDirectory\mysql.log" }
        $ErrorActionPreference = 'Continue'
        & $client --no-defaults --protocol=TCP '--host=127.0.0.1' "--port=$DatabasePort" --user=pathology_demo --connect-timeout=1 -e 'SELECT 1' pathology_lab 2>$null | Out-Null
        $ErrorActionPreference = 'Stop'
        if ($LASTEXITCODE -eq 0) { $ready = $true; break }
        Start-Sleep -Seconds 1
    }
    if (!$ready) { throw 'MySQL did not become ready.' }
    Remove-Item -LiteralPath $bootstrap
    $env:MYSQL_PWD = $null
    $env:DB_URL = "jdbc:mysql://127.0.0.1:$DatabasePort/pathology_lab"
    $env:DB_USER = 'pathology_demo'
    $env:DB_PASSWORD = $appSecret
    $env:SERVER_PORT = "$AppPort"
    $env:SERVER_ADDRESS = '127.0.0.1'
    Write-Host "Starting Pathology Lab at http://127.0.0.1:$AppPort/ . Keep this terminal open."
    & java -jar $Jar
    if ($LASTEXITCODE) { throw "Java exited with code $LASTEXITCODE." }
} finally {
    if (Test-Path -LiteralPath $bootstrap) { Remove-Item -LiteralPath $bootstrap }
    if ($dbProcess -and !$dbProcess.HasExited) {
        # MySQL 8.4 on Windows names its graceful shutdown event after the monitor process.
        $stopEvent = [Threading.EventWaitHandle]::OpenExisting("mysqld$($dbProcess.Id)_shutdown")
        try { [void]$stopEvent.Set(); [void]$dbProcess.WaitForExit(20000) }
        finally { $stopEvent.Dispose() }
    }
    foreach ($name in $previous.Keys) { [Environment]::SetEnvironmentVariable($name, $previous[$name], 'Process') }
}
