# 本地 AIGC 检测模型目录

后端启动时从 `models/aigc-zh-v3/` 加载本地 ONNX 模型，用于计算论文的 AIGC 疑似度（不调用任何外部服务）。

## 模型来源

- 基座模型：`yuchuantian/AIGC_detector_zhv3`（ICLR 2024 Spotlight 论文 *Multiscale Positive-Unlabeled Detection of AI-Generated Texts* 的中文 v3 检测器，License: Apache-2.0）
- ONNX 版本：`krito2025/aigc-detector-zh-onnx` 的 `onnx/model_quantized.onnx`（int8 量化，约 98 MB）
- 标签：`0 = 人类撰写`，`1 = AI 生成`

## 需要的文件

```text
models/aigc-zh-v3/
├─ model_quantized.onnx    # BERT 中文分类模型（约 98 MB）
└─ vocab.txt               # 词表（21128 行，约 110 KB）
```

## 下载方式

在 `backend` 目录执行：

```powershell
powershell -ExecutionPolicy Bypass -File scripts\download-aigc-model.ps1
```

默认从 `hf-mirror.com` 下载；如网络可直接访问 Hugging Face，可指定：

```powershell
powershell -ExecutionPolicy Bypass -File scripts\download-aigc-model.ps1 -BaseUrl "https://huggingface.co/krito2025/aigc-detector-zh-onnx/resolve/main"
```

## 说明

- `.onnx` 与 `vocab.txt` 文件较大，已写入 `.gitignore`，不随 Git 提交；克隆仓库后运行一次下载脚本即可。
- 若模型文件缺失，后端仍可正常启动，只是 `aigc` 字段返回 `null`，评阅页显示“未运行”，不影响其他功能。
- 模型输出是“疑似概率”，不是 AI 生成的认定结论，需教师结合原文与写作过程复核。
- 可通过环境变量覆盖路径：`AIGC_ENABLED`、`AIGC_MODEL_PATH`、`AIGC_VOCAB_PATH`。