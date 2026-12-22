# 本科毕业论文评测平台 · 一键启动脚本
# 依次完成：检查环境 -> 准备模型 -> 按需构建后端 -> 启动后端 -> 启动前端 -> 打开浏览器
$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$backend = Join-Path $root 'backend'
$backendPort = 8080
$frontendPort = 5173
$healthUrl = "http://127.0.0.1:$backendPort/api/health"
$frontendUrl = "http://127.0.0.1:$frontendPort"

function Write-Step([string]$msg) { Write-Host "[启动] $msg" -ForegroundColor Cyan }
function Write-Warn([string]$msg) { Write-Host "[提示] $msg" -ForegroundColor Yellow }
function Fail([string]$msg) { Write-Host "[错误] $msg" -ForegroundColor Red; exit 1 }

function Test-Port([int]$port) {
    $client = $null
    try {
        $client = New-Object System.Net.Sockets.TcpClient
        $iar = $client.BeginConnect('127.0.0.1', $port, $null, $null)
        $ok = $iar.AsyncWaitHandle.WaitOne(500)
        if ($ok) { $client.EndConnect($iar) }
        return $ok
    } catch {
        return $false
    } finally {
        if ($client) { try { $client.Close() } catch { } }
    }
}

function Test-BackendHealth {
    try {
        $r = Invoke-RestMethod -Uri $healthUrl -TimeoutSec 2
        return ($r -and $r.status -eq 'UP')
    } catch {
        return $false
    }
}

function Find-Java {
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += (Join-Path $env:JAVA_HOME 'bin\java.exe') }
    $candidates += 'D:\jdk-21.0.10\bin\java.exe'
    $cmd = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($cmd) { $candidates += $cmd.Source }
    foreach ($c in $candidates) {
        if (-not $c -or -not (Test-Path -LiteralPath $c)) { continue }
        $oldPref = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        try {
            $ver = (& $c -version 2>&1 | Out-String)
        } finally {
            $ErrorActionPreference = $oldPref
        }
        if ($ver -match 'version "(\d+)') {
            $major = [int]$Matches[1]
            if ($major -ge 21) { return $c }
        }
    }
    return $null
}

function Find-Maven {
    $cmd = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $candidates = @()
    if ($env:MAVEN_HOME) { $candidates += (Join-Path $env:MAVEN_HOME 'bin\mvn.cmd') }
    $candidates += 'D:\idea\IntelliJ IDEA 2025.3.3\plugins\maven\lib\maven3\bin\mvn.cmd'
    foreach ($base in @('C:\Program Files\JetBrains', 'D:\idea', 'D:\Program Files\JetBrains')) {
        if (Test-Path -LiteralPath $base) {
            Get-ChildItem -LiteralPath $base -Directory -ErrorAction SilentlyContinue | ForEach-Object {
                $candidates += (Join-Path $_.FullName 'plugins\maven\lib\maven3\bin\mvn.cmd')
            }
        }
    }
    foreach ($c in $candidates) {
        if ($c -and (Test-Path -LiteralPath $c)) { return $c }
    }
    return $null
}

try {
    Write-Host ''
    Write-Host '===== 湖南师范大学本科毕业论文评测平台 · 一键启动 =====' -ForegroundColor Green

    # 1. 检查 Java 21
    $java = Find-Java
    if (-not $java) { Fail '未找到 JDK 21。请安装 JDK 21，或在 IDEA 中确认 Project SDK 为 JDK 21。' }
    $env:JAVA_HOME = Split-Path -Parent (Split-Path -Parent $java)
    Write-Step "使用 Java：$java"

    # 2. 准备 AIGC 模型（缺失时自动下载；失败不阻断启动）
    $modelDir = Join-Path $backend 'models\aigc-zh-v3'
    $modelFile = Join-Path $modelDir 'model_quantized.onnx'
    $vocabFile = Join-Path $modelDir 'vocab.txt'
    $modelOk = (Test-Path -LiteralPath $modelFile) -and ((Get-Item -LiteralPath $modelFile).Length -ge 50000000) -and (Test-Path -LiteralPath $vocabFile)
    if (-not $modelOk) {
        Write-Step '未检测到本地 AIGC 模型，正在下载（约 98 MB，首次需要几分钟）...'
        $dl = Join-Path $backend 'scripts\download-aigc-model.ps1'
        & powershell.exe -NoProfile -ExecutionPolicy Bypass -File $dl
        $modelOk = ($LASTEXITCODE -eq 0) -and (Test-Path -LiteralPath $modelFile) -and ((Get-Item -LiteralPath $modelFile).Length -ge 50000000)
        if (-not $modelOk) {
            Write-Warn 'AIGC 模型下载失败，后端仍会启动，但评阅页的 AIGC 疑似度不可用。联网后可单独运行 backend\scripts\download-aigc-model.ps1 重试。'
        }
    } else {
        Write-Step '本地 AIGC 模型已就绪'
    }

    # 3. 准备数据库目录与前端环境变量
    $dataDir = Join-Path $backend 'data'
    if (-not (Test-Path -LiteralPath $dataDir)) { New-Item -ItemType Directory -Force -Path $dataDir | Out-Null }

    $envLocal = Join-Path $root '.env.local'
    if (-not (Test-Path -LiteralPath $envLocal)) {
        Set-Content -LiteralPath $envLocal -Value "VITE_API_BASE=http://127.0.0.1:$backendPort/api" -Encoding ASCII
        Write-Step '已生成 .env.local（指向本地后端 8080）'
    }

    # 4. 启动后端（若已在运行则直接复用）
    if (Test-Port $backendPort) {
        if (Test-BackendHealth) {
            Write-Step '检测到后端已在 8080 端口运行，直接复用'
        } else {
            Fail '8080 端口已被其他程序占用且不是本平台后端。请关闭占用程序，或修改端口后重试。'
        }
    } else {
        $jar = Join-Path $backend 'target\thesis-eval-backend-1.0.0.jar'
        $needBuild = -not (Test-Path -LiteralPath $jar)
        if (-not $needBuild) {
            $jarTime = (Get-Item -LiteralPath $jar).LastWriteTime
            $newer = Get-ChildItem -LiteralPath (Join-Path $backend 'src'), (Join-Path $backend 'pom.xml') -Recurse -File -ErrorAction SilentlyContinue |
                Where-Object { $_.LastWriteTime -gt $jarTime } | Select-Object -First 1
            if ($newer) { $needBuild = $true }
        }
        if ($needBuild) {
            Write-Step '正在编译后端（首次或源码有更新时）...'
            $mvn = Find-Maven
            if (-not $mvn) { Fail '未找到 Maven。请安装 Maven，或先用 IntelliJ IDEA 打开 backend 目录完成一次打包。' }
            $oldPref = $ErrorActionPreference
            $ErrorActionPreference = 'Continue'
            Push-Location $backend
            try {
                & $mvn -q -DskipTests package
                $buildCode = $LASTEXITCODE
            } finally {
                Pop-Location
                $ErrorActionPreference = $oldPref
            }
            if ($buildCode -ne 0 -or -not (Test-Path -LiteralPath $jar)) {
                Fail '后端编译失败，请查看上方报错，或用 IDEA 打开 backend 查看具体错误。'
            }
        }

        $oldPidFile = Join-Path $backend 'server.pid'
        if (Test-Path -LiteralPath $oldPidFile) { Remove-Item -LiteralPath $oldPidFile -Force -ErrorAction SilentlyContinue }

        Write-Step '正在启动后端（端口 8080）...'
        $outLog = Join-Path $backend 'server.log'
        $errLog = Join-Path $backend 'server_err.log'
        $proc = Start-Process -FilePath $java -ArgumentList @('-Dfile.encoding=UTF-8', '-jar', $jar) `
            -WorkingDirectory $backend -RedirectStandardOutput $outLog -RedirectStandardError $errLog -PassThru -WindowStyle Hidden
        Set-Content -LiteralPath $oldPidFile -Value $proc.Id -Encoding ASCII

        $up = $false
        for ($i = 0; $i -lt 45; $i++) {
            Start-Sleep -Seconds 2
            if ($proc.HasExited) { break }
            if (Test-BackendHealth) { $up = $true; break }
        }
        if (-not $up) {
            Write-Host '----- 后端启动日志（末尾 30 行）-----' -ForegroundColor Yellow
            if (Test-Path -LiteralPath $outLog) { Get-Content -LiteralPath $outLog -Tail 30 -Encoding UTF8 }
            if (Test-Path -LiteralPath $errLog) { Get-Content -LiteralPath $errLog -Tail 15 -Encoding UTF8 }
            try { if (-not $proc.HasExited) { Stop-Process -Id $proc.Id -Force } } catch { }
            Fail '后端启动失败。常见原因：后端重复启动导致数据库文件被占用、8080 端口被占用，或项目路径没有写入权限。'
        }
        Write-Step '后端启动成功'
    }

    # 5. 启动前端
    $npm = Get-Command npm.cmd -ErrorAction SilentlyContinue
    if (-not $npm) { $npm = Get-Command npm -ErrorAction SilentlyContinue }
    if (-not $npm) { Fail '未找到 Node.js / npm，请先安装 Node.js 18 或更高版本。' }

    if (-not (Test-Path -LiteralPath (Join-Path $root 'node_modules'))) {
        Write-Step '正在安装前端依赖（npm install）...'
        $oldPref = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        Push-Location $root
        try {
            & $npm.Source install
            $npmCode = $LASTEXITCODE
        } finally {
            Pop-Location
            $ErrorActionPreference = $oldPref
        }
        if ($npmCode -ne 0) { Fail 'npm install 失败，请检查网络后重试。' }
    }

    if (Test-Port $frontendPort) {
        Write-Step "检测到前端 $frontendPort 端口已在运行，直接复用"
    } else {
        Write-Step '正在新窗口启动前端（npm run dev）...'
        $frontendArgs = "/k title Thesis Eval Frontend && npm run dev -- --host 127.0.0.1 --port $frontendPort"
        Start-Process -FilePath 'cmd.exe' -ArgumentList $frontendArgs -WorkingDirectory $root | Out-Null

        $ready = $false
        for ($i = 0; $i -lt 30; $i++) {
            Start-Sleep -Seconds 1
            if (Test-Port $frontendPort) { $ready = $true; break }
        }
        if (-not $ready) { Write-Warn "前端可能仍在启动，请查看新打开的前端窗口输出，稍后手动访问 $frontendUrl" }
    }

    # 6. 打开浏览器与输出信息
    Start-Process $frontendUrl | Out-Null
    Write-Host ''
    Write-Host '================= 启动完成 =================' -ForegroundColor Green
    Write-Host "前端地址：$frontendUrl"
    Write-Host "后端地址：http://127.0.0.1:$backendPort"
    Write-Host "健康检查：$healthUrl"
    Write-Host "后端日志：$backend\server.log"
    Write-Host ''
    Write-Host '演示账号（密码均为 123456）：'
    Write-Host '  学生  2022080101'
    Write-Host '  教师  T1001'
    Write-Host '  管理员 admin'
    Write-Host ''
    Write-Host '停止服务：双击项目根目录的「一键停止.bat」'
    Write-Host '============================================' -ForegroundColor Green
    exit 0
} catch {
    Fail ("启动过程中出现异常：" + $_.Exception.Message)
}