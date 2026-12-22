import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
// 只注册项目实际用到的图标，避免把整套图标库打进单文件包并占用内存
import {
  ArrowDown, ArrowLeft, ArrowRight, Avatar, Brush, Calendar, ChatDotRound,
  ChatDotSquare, Check, CircleCheck, CircleCheckFilled, Clock, Close,
  Collection, CopyDocument, Crop, DataAnalysis, Delete, Document,
  DocumentChecked, Download, EditPen, Expand, Files, Fold, FullScreen,
  Guide, Hide, Histogram, HomeFilled, InfoFilled, Loading, Location, Lock,
  MagicStick, Menu, Operation, PieChart, Position, Postcard, Printer,
  Reading, Refresh, RefreshLeft, School, Search, Setting, Sunny,
  SwitchButton, Tickets, TopRight, Trophy, Upload, UploadFilled, User,
  UserFilled, View, WarningFilled, ZoomIn, ZoomOut
} from '@element-plus/icons-vue'

import App from './App.vue'
import router from './router'
import HNNU_LOGO from './assets/hnnu-logo.png'
import './styles/global.css'
import './styles/bento.css'
import './styles/bento-pages.css'

// 浏览器标签页图标使用湖南师范大学校徽
const favicon = document.createElement('link')
favicon.rel = 'icon'
favicon.type = 'image/png'
favicon.href = HNNU_LOGO
document.head.appendChild(favicon)
document.title = '湖南师范大学 · 本科毕业论文评测平台'

const app = createApp(App)

// 按需注册图标，模板里直接写 <el-icon><Upload /></el-icon>
const icons = {
  ArrowDown, ArrowLeft, ArrowRight, Avatar, Brush, Calendar, ChatDotRound,
  ChatDotSquare, Check, CircleCheck, CircleCheckFilled, Clock, Close,
  Collection, CopyDocument, Crop, DataAnalysis, Delete, Document,
  DocumentChecked, Download, EditPen, Expand, Files, Fold, FullScreen,
  Guide, Hide, Histogram, HomeFilled, InfoFilled, Loading, Location, Lock,
  MagicStick, Menu, Operation, PieChart, Position, Postcard, Printer,
  Reading, Refresh, RefreshLeft, School, Search, Setting, Sunny,
  SwitchButton, Tickets, TopRight, Trophy, Upload, UploadFilled, User,
  UserFilled, View, WarningFilled, ZoomIn, ZoomOut
}
for (const [key, component] of Object.entries(icons)) {
  app.component(key, component)
}

app.use(ElementPlus, { locale: zhCn })
app.use(router)
app.mount('#app')