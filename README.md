# 湖南师范大学 · 本科毕业论文评测平台（前端）

基于 **Vue 3 + Vite 5 + Vue Router 4 + Element Plus** 的本科毕业论文评阅前端项目，包含学生端、教师端、管理员端三套工作台，支持本地模拟数据与 Spring Boot 后端两种模式。

没有启动后端也能直接运行：后端不可用时前端会自动使用本地演示数据，方便在本地查看和调试全部页面。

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

### Windows 一键启动

Windows 用户也可以直接双击项目根目录的 **`启动.bat`**：首次运行会自动执行 `npm install`，随后启动开发服务器。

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

## 五、连接后端（可选）

默认不配置也能运行。需要联调 Spring Boot 后端时，在项目根目录新建 `.env.local`：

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
│  │  ├─ student/             # 学生端：工作台、上传、我的论文
│  │  ├─ teacher/             # 教师端：工作台、审查论文、评阅助手、评阅意见
│  │  ├─ admin/               # 管理端：管理台、标准、角色权限
│  │  ├─ reader/              # 独立全屏论文查看器
│  │  ├─ Login.vue            # 登录页
│  │  ├─ Settings.vue         # 独立全屏设置页
│  │  └─ PapersLibrary.vue    # 教师 / 管理员共用论文库
│  ├─ App.vue                 # 根组件
│  └─ main.js                 # 应用入口
├─ .env.example
├─ index.html
├─ vite.config.js
├─ package.json
└─ 启动.bat                   # Windows 一键启动脚本
```

## 九、主要功能

- **学生端**：工作台、上传论文、我的论文；论文查看器严格只读（翻页、搜索、缩放、下载 PDF / Word），不展示评测结果与 AI 能力。
- **教师端**：评阅工作台、审查论文、评阅助手（与工作台数据联动）、论文库、评阅意见填写、原文批注。
- **管理员端**：管理台、论文库、评价标准与模板、角色与权限。
- **通用能力**：独立全屏设置页、界面偏好持久化、响应式移动端抽屉导航、本地导出 PDF / Word。