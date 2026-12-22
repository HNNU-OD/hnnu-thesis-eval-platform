# 停止由「一键启动.bat」启动的后端与前端
$ErrorActionPreference = 'SilentlyContinue'

$root = Split-Path -Parent $PSScriptRoot
$backend = Join-Path $root 'backend'

function Stop-ListeningPort([int]$port) {
    $stopped = $false
    try {
        $conns = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
        $pids = $conns | Select-Object -ExpandProperty OwningProcess -Unique
        foreach ($procId in $pids) {
            if ($procId -and $procId -gt 0) {
                & taskkill.exe /PID $procId /T /F 2>$null | Out-Null
                $stopped = $true
            }
        }
    } catch { }
    return $stopped
}

$pidFile = Join-Path $backend 'server.pid'
if (Test-Path -LiteralPath $pidFile) {
    $serverPid = (Get-Content -LiteralPath $pidFile -ErrorAction SilentlyContinue | Select-Object -First 1)
    if ($serverPid -and $serverPid -match '^\d+$') {
        & taskkill.exe /PID ([int]$serverPid) /T /F 2>$null | Out-Null
    }
    Remove-Item -LiteralPath $pidFile -Force -ErrorAction SilentlyContinue
    Write-Host "[停止] 已停止后端进程 $serverPid" -ForegroundColor Cyan
}

if (Stop-ListeningPort 8080) { Write-Host '[停止] 已清理 8080 端口上的残留后端进程' -ForegroundColor Cyan }
if (Stop-ListeningPort 5173) { Write-Host '[停止] 已停止前端开发服务器（5173）' -ForegroundColor Cyan }

Write-Host '后端与前端已停止。' -ForegroundColor Green
exit 0