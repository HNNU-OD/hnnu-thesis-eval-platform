@echo off
chcp 65001 >nul
cd /d "%~dp0"
echo 正在启动 本科毕业论文评测平台 ...
if not exist node_modules (
  echo 首次运行，正在安装依赖，请稍候...
  call npm install
)
call npm run dev
pause