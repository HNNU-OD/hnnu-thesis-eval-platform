# 湖南师范大学 · 本科毕业论文评测平台（前端 + 后端）

基于 **Vue 3 + Vite 5 + Vue Router 4 + Element Plus** 的前端与 **Spring Boot 3.5 / Java 21** 的后端，包含学生端、教师端、管理员端三套工作台，支持真实后端评测与本地模拟数据两种模式。

- 学生端：上传论文、形式审查（格式/结构/语言/引用著录问题清单与修改建议），不展示内容评分。
- 教师端：上传论文并自动评测、查看五维评分与指标证据、批阅终评、查看分组与等级、按教师终评分校准回归模型。
- 管理员端：评价标准与模板、角色与权限、论文库。

没有启动后端也能直接运行：后端不可用时前端会自动使用本地演示数据，方便查看页面；形式审查、内容评分、分组与模型校准需要启动后端。

**相关文档**：

- 前后端接口文档：[docs/前后端接口文档.md](docs/前后端接口文档.md)
- 评分与评阅依据说明：[docs/评分与评阅依据说明.md](docs/评分与评阅依据说明.md)
- 后端 IDEA 导入与配置说明：[backend/README.md](backend/README.md)

---

## 一、下载代码

### 方式 1：直接下载压缩包（最简单）

1. 打开 GitHub 仓库主页：<https://github.com/HNNU-OD/hnnu-thesis-eval-platform>
2. 点击页面右上角绿色的 **Code** 按钮，选择 **Download ZIP**。
3. 下载完成后解压到一个目录，例如 `E:\shixun\thesis-eval-platform`。

### 方式 2：使用 Git 克隆

已安装 Git 的话，可以在终端执行：

```bash
git clone https://github.com/HNNU-OD/hnnu-thesis-eval-platform.git
cd hnnu-thesis-eval-platform
```

如果想直接拉取协作分支 `hjh`：

```bash
git clone -b hjh https://github.com/HNNU-OD/hnnu-thesis-eval-platform.git
cd hnnu-thesis-eval-platform
```

---

## 二、准备运行环境

需要先在本机安装 **Node.js 18 或更高版本**（推荐 Node.js 20 / 22 LTS），安装包自带 `npm`。

- Node.js 下载地址：<https://nodejs.org/zh-cn/download>
- 安装完成后，重新打开终端，执行下面命令确认环境：

```bash
node -v
npm -v
```

能正常显示版本号即可继续。若提示找不到命令，请重启终端或检查 Node.js 是否已加入系统环境变量。

---

## 三、安装依赖并启动

在项目根目录（能看到 `package.json` 的那个目录）打开终端，依次执行：

```bash
npm install
npm run dev
```

启动成功后终端会显示类似内容：

```text
Local:   http://127.0.0.1:5173/
```

浏览器一般会自动打开页面；如果没有自动打开，手动访问 <http://127.0.0.1:5173> 即可。

> 运行期间请保持终端窗口打开；需要停止服务时，在终端按 `Ctrl + C`。

### Windows 一键启动（前端 + 后端）

Windows 用户可以直接双击项目根目录的 **`一键启动.bat`**（原有的 `启动.bat` 也会调用它）：脚本会自动检查 JDK 21 与 Node.js、模型缺失时下载本地 AIGC 模型、按需编译并启动后端（端口 8080）、启动前端开发服务器（端口 5173）并打开浏览器；如果后端已经在运行则直接复用，不会重复启动导致数据库被占用。停止服务请双击 **`一键停止.bat`**。

> 截图里出现 `Unable to open JDBC ... jdbc:h2:file:./data/db/thesis_eval` 与“请先运行 download-aigc-model.ps1 下载模型”，通常是**后端已经有一个实例在运行**（H2 文件库被占用）或者**启动时的工作目录不是 `backend`**（相对路径 `./data`、`./models` 找不到）。请先停掉旧的 Java 进程再运行一键启动脚本，或使用 `一键停止.bat` 清理。

### 国内网络安装较慢时（可选）

```bash
npm config set registry https://registry.npmmirror.com
npm install
```

---

## 四、演示账号

| 角色 | 账号 | 密码 |
| --- | --- | --- |
| 学生 | `2022080101` | `123456` |
| 教师 | `T1001` | `123456` |
| 管理员 | `admin` | `123456` |

---

## 五、启动后端（Spring Boot / IDEA）

后端位于 `backend/` 目录，需要 **JDK 21 + Maven**，默认使用 H2 文件库（零配置）与本地启发式评价器（无需 LLM 密钥）。本地查重与 AIGC 疑似度检测同样离线运行，AIGC 模型（约 98 MB）需首次执行 `backend/scripts/download-aigc-model.ps1` 下载，详见 [backend/models/README.md](backend/models/README.md)。

- **IDEA 方式**：`File → Open` 打开 `backend` 目录，等待 Maven 导入后运行 `com.hnnu.thesiseval.ThesisEvalApplication`（Working directory 设为 `backend`）。
- **命令行方式**：

```bash
cd backend
mvn -DskipTests package
java -jar target/thesis-eval-backend-1.0.0.jar
```

后端健康检查：<http://127.0.0.1:8080/api/health>。更详细的 IDEA 导入、MySQL 切换、接入 DeepSeek/OpenAI 兼容大模型配置见 [backend/README.md](backend/README.md)。

前后端联调时，在项目根目录新建 `.env.local`：

```dotenv
VITE_API_BASE=http://127.0.0.1:8080/api
```

修改环境变量后需要重新执行 `npm run dev`。

---

## 六、常用命令

| 命令 | 作用 |
| --- | --- |
| `npm install` | 安装项目依赖（首次运行前执行一次） |
| `npm run dev` | 启动本地开发服务器，默认 `http://127.0.0.1:5173` |
| `npm run build` | 构建生产版本，产物为 `dist/index.html` 单文件 |
| `npm run preview` | 本地预览构建后的页面 |

---

## 七、常见问题

**1. 提示 `npm` / `node` 不是内部或外部命令**

尚未安装 Node.js，或安装后没有重新打开终端。安装 Node.js LTS 后重开终端再试。

**2. 提示 `'vite' 不是内部或外部命令`**

还没有安装依赖，先在项目根目录执行 `npm install`。

**3. 5173 端口被占用**

可以换一个端口启动：

```bash
npm run dev -- --port 5174
```

**4. 页面打开空白或数据不对**

先确认终端里的 `npm run dev` 没有报错，再强制刷新浏览器（`Ctrl + F5`）。如仍异常，删除 `node_modules` 后重新 `npm install`。

---

## 八、项目结构

```text
.
├─ src/
│  ├─ api/                    # 后端接口封装（含超时与降级处理）
│  ├─ assets/                 # 图片等静态资源
│  ├─ layout/                 # 主布局（桌面侧栏 / 移动端抽屉 / 顶栏）
│  ├─ mock/                   # 本地演示数据与论文分页内容
│  ├─ router/                 # 路由与登录 / 角色守卫
│  ├─ store/                  # 轻量响应式状态（登录、论文、评阅、偏好、助手等）
│  ├─ styles/                 # 全局样式与 Bento 设计样式
│  ├─ utils/                  # 工具模块（PDF / Word 导出等）
│  ├─ views/
│  │  ├─ student/             # 学生端：工作台、上传、我的论文（形式审查报告）
│  │  ├─ teacher/             # 教师端：工作台、上传论文、审查论文、分组与分等级、评阅助手、评阅意见
│  │  ├─ admin/               # 管理端：管理台、标准、角色权限
│  │  ├─ reader/              # 独立全屏论文查看器
│  │  ├─ Login.vue            # 登录页
│  │  ├─ Settings.vue         # 独立全屏设置页
│  │  └─ PapersLibrary.vue    # 教师 / 管理员共用论文库
│  ├─ App.vue                 # 根组件
│  └─ main.js                 # 应用入口
├─ backend/                   # Spring Boot 后端（见 backend/README.md）
├─ docs/                      # 接口文档与评分依据说明
├─ .env.example
├─ index.html
├─ vite.config.js
├─ package.json
└─ 启动.bat                   # Windows 一键启动脚本
```

## 九、主要功能

- **学生端**：工作台、上传论文、我的论文；通过形式审查报告查看格式、结构、语言与引用著录问题清单、依据和修改建议，支持重新检测；不展示内容评分、评语与评阅记录。
- **教师端**：上传论文并触发异步评测（形式审查 → 本地查重与 AIGC 疑似度检测 → 五维内容初评 → 回归校准 → 定级）；审查论文、查看指标级证据、本地检测结果与系统初评依据；填写评阅意见、教师终评分与等级并确认终评锁定；查看分组、排名、等级与优秀候选；用教师终评分重新校准岭回归模型；原文批注。
- **管理员端**：管理台、论文库、评价标准与模板（五维权重合计校验、格式检查类别）、角色与权限（启用/停用账号）。
- **通用能力**：独立全屏设置页、界面偏好持久化、响应式移动端抽屉导航、本地导出 PDF / Word。