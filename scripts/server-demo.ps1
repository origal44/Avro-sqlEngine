# Starts the query server, sends example requests, then lets you type your own SQL.
# Run from anywhere:  powershell -ExecutionPolicy Bypass -File scripts\server-demo.ps1
param(
    [int]$Port = 7070,
    [switch]$NoInteractive
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$base = "http://localhost:$Port"

function Test-Server {
    try { Invoke-WebRequest -UseBasicParsing "$base/health" -TimeoutSec 2 | Out-Null; return $true } catch { return $false }
}

function Send-Body([string]$body) {
    $bytes = [Text.Encoding]::UTF8.GetBytes($body)
    try {
        $r = Invoke-WebRequest -UseBasicParsing -Method Post -Uri "$base/query" `
            -ContentType 'application/json; charset=utf-8' -Body $bytes
        return @{ Status = [int]$r.StatusCode; Content = $r.Content }
    } catch [System.Net.WebException] {
        $resp = $_.Exception.Response
        if ($null -eq $resp) { throw }
        return @{ Status = [int]$resp.StatusCode; Content = $_.ErrorDetails.Message }
    }
}

function Format-Value($v) {
    if ($null -eq $v) { return 'NULL' }
    if ($v -is [string] -and $v.Length -eq 0) { return "''" }
    return [string]$v
}

function Show-Reply([string]$label, [string]$sql, [string]$body) {
    Write-Host ''
    Write-Host "=== $label" -ForegroundColor Cyan
    Write-Host "request : $body" -ForegroundColor DarkGray
    $reply = Send-Body $body
    $color = if ($reply.Status -lt 300) { 'Green' } elseif ($reply.Status -lt 500) { 'Yellow' } else { 'Red' }
    Write-Host "status  : $($reply.Status)" -ForegroundColor $color
    Write-Host "response: $($reply.Content)" -ForegroundColor DarkGray

    $json = $reply.Content | ConvertFrom-Json
    if ($json.error) {
        Write-Host "$($json.error.type): $($json.error.message)" -ForegroundColor $color
        if ($json.error.position -and $sql -and -not $sql.Contains("`n")) {
            Write-Host "  $sql"
            Write-Host ('  ' + (' ' * ($json.error.position - 1)) + '^') -ForegroundColor $color
        }
        return
    }
    $names = @($json.columns | ForEach-Object { $_.name })
    Write-Host ''
    Write-Host ('  ' + ($names -join ' | '))
    Write-Host ('  ' + ('-' * [Math]::Max(4, ($names -join ' | ').Length)))
    foreach ($row in $json.rows) {
        Write-Host ('  ' + ((@($row) | ForEach-Object { Format-Value $_ }) -join ' | '))
    }
    Write-Host "  ($(@($json.rows).Count) rows)" -ForegroundColor DarkGray
}

function Show-Query([string]$label, [string]$sql) {
    Show-Reply $label $sql (@{ sql = $sql } | ConvertTo-Json -Compress)
}

$server = $null
try {
    if (Test-Server) {
        Write-Host "A server is already running on port $Port; using it." -ForegroundColor DarkGray
    } else {
        Write-Host "Starting the server on port $Port (first run compiles, give it a moment)..."
        $env:PORT = "$Port"
        $server = Start-Process -FilePath 'mvn.cmd' -ArgumentList '-q', 'compile', 'exec:java' `
            -WorkingDirectory $root -PassThru -WindowStyle Minimized
        $deadline = (Get-Date).AddSeconds(120)
        while (-not (Test-Server)) {
            if ($server.HasExited) { throw "The server stopped during startup. Run 'mvn compile exec:java' to see why." }
            if ((Get-Date) -gt $deadline) { throw "The server didn't answer on $base within 2 minutes." }
            Start-Sleep -Milliseconds 500
        }
        Write-Host "Server is up at $base (its log is in the minimized window)." -ForegroundColor Green
    }

    Show-Query 'Valid query' 'SELECT name FROM users;'
    Show-Query 'Lexical error: string never closed' "SELECT 'oops FROM t"
    Show-Query 'Lexical error: character no token can start with' 'SELECT # FROM t'
    Show-Reply 'Broken JSON' $null '{"sql": '
    Show-Reply 'Missing sql field' $null '{}'

    if (-not $NoInteractive) {
        Write-Host ''
        Write-Host 'Now type your own SQL. Press Enter on an empty line to quit.' -ForegroundColor Cyan
        while ($true) {
            $sql = Read-Host 'sql'
            if ([string]::IsNullOrWhiteSpace($sql)) { break }
            Show-Query 'Your query' $sql
        }
    }
} finally {
    if ($server -and -not $server.HasExited) {
        # mvn.cmd starts java as a child process, so stop the whole tree.
        taskkill /PID $server.Id /T /F | Out-Null
        Write-Host ''
        Write-Host 'Server stopped.' -ForegroundColor DarkGray
    }
}
