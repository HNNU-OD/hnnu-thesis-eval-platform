# 湖南师范大学 · 本科毕业论文评测平台（前端）

面向本科毕业论文评阅场景的前端项目，基于 **Vue 3 + Vite 5 + Vue Router 4 + Element Plus** 构建，包含学生、教师、管理员三端工作台，支持本地演示数据与 Spring Boot 后端两种运行模式。

## 功能概览

- **学生端**：工作台、上传论文、我的论文；论文查看器严格只读（翻页、搜索、缩放、下载 PDF / Word），不展示任何评测结果与 AI 能力。
- **教师端**：评阅工作台、审查论文、评阅助手（与工作台数据联动）、论文库、评阅意见填写、原文批注。
- **管理员端**：管理台、论文库、评价标准与模板、角色与权限。
- **通用能力**：独立全屏设置页、界面偏好持久化、响应式移动端抽屉导航、导出 PDF / Word。

## 技术栈

- Vue 3（`<script setup>`）
- Vite 5 + `vite-plugin-singlefile`
- Vue Router 4（Hash 模式）
- Element Plus 2 + `@element-plus/icons-vue`

## 快速开始

环境要求：Node.js ≥ 18。

```bash
npm install
npm run dev      # 启动开发服务器，默认 http://127.0.0.1:5173
npm run build    # 构建到 dist/（单文件 index.html）
npm run preview  # 本地预览构建产物
```

Windows 用户也可以直接双击根目录的 `启动.bat`。

## 环境变量

复制 `.env.example` 为 `.env.local` 后按需修改：

```dotenv
VITE_API_BASE=http://127.0.0.1:8080/api
```

- 后端可用时自动连接接口并同步论文、评阅记录与评价标准。
- 后端不可用时自动降级为本地模拟数据，并通过 `localStorage` 持久化，可直接预览全部界面。

## 演示账号

| 角色 | 账号 | 密码 | 说明 |
| --- | --- | --- | --- |
| 学生 | `2022080101` | `123456` | 张明 · 信息科学与工程学院 |
| 教师 | `T1001` | `123456` | 李华 · 教师评阅 |
| 管理员 | `admin` | `123456` | 教务管理员 |

## 目录结构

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
├─ .editorconfig
├─ .gitignore
├─ index.html
├─ vite.config.js
└─ package.json
```

## 路由说明

| 路径 | 页面 | 可访问角色 |
| --- | --- | --- |
| `/login` | 登录 | 公开 |
| `/student/dashboard` | 学生工作台 | 学生 |
| `/student/upload` | 上传论文 | 学生 |
| `/student/papers` | 我的论文 | 学生 |
| `/teacher/dashboard` | 评阅工作台 | 教师 |
| `/teacher/papers` | 审查论文 | 教师 |
| `/teacher/assistant` | 评阅助手 | 教师 |
| `/teacher/library` | 论文库 | 教师 |
| `/teacher/report/:id?` | 评阅意见 | 教师 |
| `/admin/dashboard` | 管理台 | 管理员 |
| `/admin/library` | 论文库 | 管理员 |
| `/admin/standards` | 评价标准与模板 | 管理员 |
| `/admin/roles` | 角色与权限 | 管理员 |
| `/reader/:id?` | 论文查看 / 批注 | 所有已登录角色 |
| `/settings` | 设置 | 所有已登录角色 |

## 构建与部署

```bash
npm run build
```

构建产物位于 `dist/`，通过 `vite-plugin-singlefile` 内联为单个 `index.html`，可直接上传到任意静态托管平台，也可以直接双击本地打开预览。

## 说明

- 前端路由守卫按角色隔离访问，学生角色仅允许访问学生端页面、只读论文查看器与设置页。
- 评阅助手为纯前端本地规则实现，基于当前工作台论文数据生成回答，不依赖外部 AI 服务。
- 论文查看器中的 PDF / Word 导出均在浏览器本地生成，无需后端参与。