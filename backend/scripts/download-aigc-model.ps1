# 下载本地中文 AIGC 检测模型（yuchuantian/AIGC_detector_zhv3 的 int8 ONNX 版本）
# 用法：在 backend 目录执行
#   powershell -ExecutionPolicy Bypass -File scripts\download-aigc-model.ps1
# 默认先尝试 Hugging Face，失败后自动改用 hf-mirror.com 镜像。

param(
    [string]$BaseUrl = "",
    [string]$OutDir = (Join-Path $PSScriptRoot "..\models\aigc-zh-v3")
)

$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

$bases = if ($BaseUrl) { @($BaseUrl.TrimEnd('/')) } else {
    @(
        "https://huggingface.co/krito2025/aigc-detector-zh-onnx/resolve/main",
        "https://hf-mirror.com/krito2025/aigc-detector-zh-onnx/resolve/main"
    )
}

$files = @(
    @{ Name = "vocab.txt"; Path = "vocab.txt"; MinBytes = 50000 },
    @{ Name = "model_quantized.onnx"; Path = "onnx/model_quantized.onnx"; MinBytes = 50000000 }
)

function Get-FileWithFallback {
    param([string]$RelPath, [string]$Dest, [long]$MinBytes, [string]$FileName)
    if ((Test-Path $Dest) -and ((Get-Item $Dest).Length -ge $MinBytes)) {
        Write-Host "[跳过] $FileName 已存在，大小 $((Get-Item $Dest).Length) 字节"
        return
    }
    foreach ($base in $bases) {
        $url = "$base/$RelPath"
        try {
            Write-Host "[下载] $FileName <- $url"
            Invoke-WebRequest -Uri $url -OutFile $Dest -UseBasicParsing -TimeoutSec 600
            $size = (Get-Item $Dest).Length
            if ($size -ge $MinBytes) {
                Write-Host "[完成] $FileName 大小 $size 字节"
                return
            }
            Write-Host "[重试] 文件不完整（$size 字节），尝试下一个地址"
        } catch {
            Write-Host "[失败] $url : $($_.Exception.Message)"
        }
    }
    throw "下载失败：$FileName，请检查网络后重试，或使用 -BaseUrl 指定可用镜像地址"
}

foreach ($f in $files) {
    Get-FileWithFallback -RelPath $f.Path -Dest (Join-Path $OutDir $f.Name) -MinBytes $f.MinBytes -FileName $f.Name
}

Write-Host "模型已就绪：$((Resolve-Path $OutDir).Path)"
Write-Host "启动后端即可自动加载（无需任何外部 API）。"