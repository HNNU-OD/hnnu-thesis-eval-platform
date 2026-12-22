# 后端服务（Spring Boot 3.5 / Java 21）

`hnnu-thesis-eval-platform` 的后端实现，提供认证、论文上传与解析、形式审查、内容初评、回归校准、教师评阅、批注、评价标准、分组分等级、用户管理与模型校准接口。

完整的接口字段与调用约定见 [docs/前后端接口文档.md](../docs/前后端接口文档.md)，评分依据与算法说明见 [docs/评分与评阅依据说明.md](../docs/评分与评阅依据说明.md)。

---

## 1. 用 IntelliJ IDEA 打开与运行

1. **准备环境**
   - JDK 21（IDEA 菜单 `File → Project Structure → Project SDK` 选择 JDK 21）
   - Maven 3.9+（IDEA 自带 Maven 即可）
2. **打开项目**
   - IDEA 选择 `File → Open`，打开本目录 `backend`（注意是 `backend` 文件夹，不是仓库根目录），等待 Maven 自动导入依赖。
   - 或打开仓库根目录后，右键 `backend/pom.xml` → `Add as Maven Project`。
3. **配置运行**
   - 新建 `Spring Boot` 运行配置（或在 `ThesisEvalApplication` 上直接点击运行），Main class：`com.hnnu.thesiseval.ThesisEvalApplication`，Working directory 设为 `backend` 目录（确保 `./data` 落在 `backend/data`）。
   - 默认端口 `8080`，启动后访问 <http://127.0.0.1:8080/api/health> 返回 `{"status":"UP",...}` 即成功。
4. **首次启动会自动初始化**
   - H2 文件数据库：`backend/data/db/thesis_eval`
   - 上传文件目录：`backend/data/uploads`
   - 演示账号（密码均为 `123456`）：

| 角色 | 账号 | 姓名 |
| --- | --- | --- |
| 学生 | `2022080101` | 张明（计算机科学与技术） |
| 学生 | `2022080215` | 王雨桐（软件工程） |
| 教师 | `T1001` | 李华（副教授） |
| 教师 | `T1002` | 陈立（教授） |
| 管理员 | `admin` | 教务管理员 |

> 重置演示数据：停止后端，删除 `backend/data` 目录后重新启动即可。

---

## 2. 命令行构建与运行

在 `backend` 目录执行：

```bash
# 打包（跳过测试）
mvn -DskipTests package

# 运行
java -jar target/thesis-eval-backend-1.0.0.jar

# 指定端口
java -jar target/thesis-eval-backend-1.0.0.jar --server.port=8080
```

Windows 下若 `mvn` 不在 PATH，可直接用 IDEA 自带 Maven：

```powershell
$env:JAVA_HOME = "D:\jdk-21.0.10"
& "D:\idea\IntelliJ IDEA 2025.3.3\plugins\maven\lib\maven3\bin\mvn.cmd" -DskipTests package
```

> 重新打包前请先停止正在运行的后端进程，否则 Windows 会锁定 `target/thesis-eval-backend-1.0.0.jar`。

---

## 3. 数据库配置

默认使用 H2 文件库，无需安装数据库。切换到 MySQL 8：

1. 在 MySQL 中建库：

```sql
CREATE DATABASE thesis_eval DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_general_ci;
```

2. 启动时启用 `mysql` profile，并通过环境变量或 `application-mysql.yml` 配置连接：

```bash
java -jar target/thesis-eval-backend-1.0.0.jar --spring.profiles.active=mysql
```

支持环境变量：`DB_HOST`（默认 127.0.0.1）、`DB_PORT`（3306）、`DB_NAME`（thesis_eval）、`DB_USERNAME`（root）、`DB_PASSWORD`（123456）。IDEA 中可在运行配置的 `Environment variables` 或 `Active profiles` 中填写 `mysql`。

---

## 4. 大模型（LLM）配置

默认 `app.llm.enabled=false`，使用本地可解释启发式评价器（`provider=heuristic-demo`），无需任何密钥即可演示完整流程。

接入 OpenAI 兼容接口（DeepSeek / 通义千问 / OpenAI 等），在 IDEA 运行配置的 `Environment variables` 设置：

```dotenv
LLM_ENABLED=true
LLM_BASE_URL=https://api.deepseek.com/v1
LLM_API_KEY=sk-你的密钥
LLM_MODEL=deepseek-chat
```

也可以在 `application.yml` 中直接修改 `app.llm.*`。说明：

- 请求地址为 `${LLM_BASE_URL}/chat/completions`（OpenAI 兼容格式），超时 90 秒；
- 论文正文截取前 `max-chars`（默认 18000）字符送入模型；
- 大模型调用失败、返回格式非法时自动回退启发式，并在报告中标记 `provider=llm-fallback`；
- 其余配置：`app.token-secret` 生产环境请改掉；`app.regression.min-samples`（默认 5）、`app.regression.ridge-lambda`（默认 0.2）。

---

## 4.1 本地查重与 AIGC 检测（离线，不调用外部服务）

平台自带两项完全本地运行的检测，在形式审查之后自动执行，结果只作教师参考，不参与评分/等级/分组：

- **文字复制比**：`LocalSimilarityDetector` 用 13 字符滑窗指纹与平台内其他已上传论文比对，返回复制比、命中来源论文及重复片段（仅覆盖平台论文库，不是知网/万方查重）。
- **AIGC 疑似度**：`LocalAigcDetector` 用 ONNX Runtime 加载本地中文 BERT 分类模型（`yuchuantian/AIGC_detector_zhv3` 的 int8 版本），对长文均匀抽取最多 6 个 384-token 窗口逐窗推理并汇总，返回疑似度、各窗口疑似度与片段。

首次使用需下载模型文件（约 98 MB，已加入 `.gitignore` 不随仓库提交）。在 `backend` 目录执行：

```powershell
powershell -ExecutionPolicy Bypass -File scripts\download-aigc-model.ps1
```

脚本默认先试 Hugging Face、失败自动切换 `hf-mirror.com`，下载到 `backend/models/aigc-zh-v3/`。模型来源、文件清单和手动下载方式见 [models/README.md](models/README.md)。

- 模型缺失时后端仍可正常启动，只是 AIGC 疑似度返回 `null`，不影响其他功能。
- 相关配置在 `application.yml` 的 `app.aigc.*`（`enabled`、`model-path`、`vocab-path`、`max-chunks`、`chunk-tokens`、`stride-tokens`、`max-chars`）与 `app.similarity.*`，阈值取自评价标准中的 `thresholds.similarity`（默认 20）和 `thresholds.aigc`（默认 40）。
- 若 IDEA 中启动时提示找不到模型，确认运行配置的 Working directory 是 `backend`，或设置环境变量 `AIGC_MODEL_PATH`、`AIGC_VOCAB_PATH` 为绝对路径。

---

## 5. 一次完整演示流程

1. 启动后端，再在仓库根目录执行 `npm install && npm run dev` 启动前端（`.env.local` 中设置 `VITE_API_BASE=http://127.0.0.1:8080/api`）。
2. 教师登录（`T1001 / 123456`）→「上传论文」上传 `较好样本.docx`，提交后平台自动评测，约 1–3 秒（启发式）或更久（LLM）。
3. 在「审查论文」→「填写评阅意见」查看五维得分、指标证据、优势/不足/建议、内容问题，填写教师终评分（如 88），保存并「确认终评并锁定」。
4. 重复上传/评阅至少 5 篇（可调整终评分形成差异），在「分组与分等级」点击「用教师终评分重新校准」。
5. 查看分组、排名、等级、优秀候选与模型系数。
6. 学生登录（`2022080101 / 123456`）→「上传论文」上传文档 →「我的论文」→「形式审查」查看格式问题清单与修改建议（看不到内容评分与评阅）。

---

## 6. 目录结构

```text
backend/
├─ pom.xml
└─ src/main/
   ├─ java/com/hnnu/thesiseval/
   │  ├─ ThesisEvalApplication.java
   │  ├─ auth/          登录、Token、拦截器、AuthContext
   │  ├─ user/          用户实体、用户管理接口
   │  ├─ config/        application 配置绑定、WebConfig、异步线程池、数据初始化
   │  ├─ common/        业务异常、全局异常处理、JSON 工具
   │  ├─ paper/         论文实体、格式/内容报告实体、PaperService、PaperController
   │  ├─ checker/       FormatCheckerService（112 项规则）、TextExtractor（docx/doc/pdf）
   │  ├─ evaluation/    LlmClient、RubricPromptBuilder、HeuristicContentEvaluator、EvaluationPipeline
   │  ├─ regression/    回归校准服务、模型实体与接口
   │  ├─ detection/     LocalSimilarityDetector（本地查重）、LocalAigcDetector + BertWordPieceTokenizer（本地 AIGC 检测）
   │  ├─ review/        教师评阅实体、服务与接口
   │  ├─ grouping/      分组与分等级
   │  ├─ annotation/    原文批注
   │  ├─ standard/      评价标准、等级区间、格式分类
   │  └─ storage/       上传文件存储
   └─ resources/
      ├─ application.yml
      └─ application-mysql.yml
```

---

## 7. 常见问题

- **8080 端口被占用**：`java -jar ... --server.port=8081`，同时把前端 `.env.local` 的 `VITE_API_BASE` 改为对应端口。
- **前端登录后仍提示未连接后端**：确认后端已启动、`VITE_API_BASE` 正确，且修改 `.env.local` 后重启了 `npm run dev`。
- **上传 413 或过大**：单文件上限 50MB（`spring.servlet.multipart.max-file-size`）。
- **形式审查对某份论文误报较多**：优先检查是否上传 `.docx`（`doc`/`pdf` 无法读取段落格式，只能做文本层面检查）；`PENDING_REVIEW` 项表示需人工复核。
- **模型训练提示样本不足**：至少需要 5 篇已完成「确认终评并锁定」的论文；调用 `POST /api/model/calibrate` 时 `minSamples` 最低可设为 3。
- **AIGC 疑似度显示“未运行”**：检查 `backend/models/aigc-zh-v3/model_quantized.onnx`（约 98 MB）和 `vocab.txt` 是否存在，缺失时执行 `scripts\download-aigc-model.ps1` 后重启后端；启动日志会打印“本地 AIGC 检测模型加载成功”。
- **想重置所有数据**：停服务后删除 `backend/data` 再启动。