import { createRouter, createWebHashHistory } from 'vue-router'
import MainLayout from '../layout/MainLayout.vue'
import { auth, initAuth, logout, roleHome, ROLE_NAMES } from '../store/auth'

/**
 * 路由按角色分为三套独立命名空间，互不共用：
 * - /student/**  学生工作台：工作台、上传、我的论文（仅展示提交 / 审阅状态，不展示评测结果）
 * - /teacher/**  教师工作台：评阅工作台、评阅论文、论文库、评阅意见（从论文进入）
 * - /admin/**    管理工作台：管理台、论文库、评价标准与模板、角色与权限
 * 独立全屏页：/login 登录页、/reader/:id? 论文查看 / 批注
 * meta.role 限定可访问角色；meta.menu 指定侧边栏高亮项
 */
const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('../views/Login.vue'),
    meta: { title: '登录', public: true }
  },
  {
    // 论文查看 / 批注：独立全屏界面（不套用主布局），从各角色论文列表的「查看原文」进入
    path: '/reader/:id?',
    name: 'ThesisReader',
    component: () => import('../views/reader/ThesisReader.vue'),
    meta: { title: '论文查看', anyRole: true }
  },
  {
    // 设置：独立全屏界面（不套用主布局），从左下角用户菜单 / 移动端抽屉进入
    path: '/settings',
    name: 'Settings',
    component: () => import('../views/Settings.vue'),
    meta: { title: '设置', anyRole: true }
  },
  {
    path: '/',
    component: MainLayout,
    children: [
      /* ===================== 学生 ===================== */
      {
        path: 'student/dashboard',
        name: 'StudentDashboard',
        component: () => import('../views/student/StudentDashboard.vue'),
        meta: { title: '工作台', role: 'student', menu: '/student/dashboard' }
      },
      {
        path: 'student/upload',
        name: 'StudentUpload',
        component: () => import('../views/student/Upload.vue'),
        meta: { title: '上传论文', role: 'student', menu: '/student/upload' }
      },
      {
        path: 'student/papers',
        name: 'StudentPapers',
        component: () => import('../views/student/StudentPapers.vue'),
        meta: { title: '我的论文', role: 'student', menu: '/student/papers' }
      },
      // 学生端不展示评测结果（格式检测 / 质量评测 / 评测报告页面暂不开放给学生）

      /* ===================== 教师 ===================== */
      {
        path: 'teacher/dashboard',
        name: 'TeacherDashboard',
        component: () => import('../views/teacher/TeacherDashboard.vue'),
        meta: { title: '评阅工作台', role: 'teacher', menu: '/teacher/dashboard' }
      },
      {
        path: 'teacher/upload',
        name: 'TeacherUpload',
        component: () => import('../views/teacher/TeacherUpload.vue'),
        meta: { title: '上传论文', role: 'teacher', menu: '/teacher/upload' }
      },
      {
        path: 'teacher/papers',
        name: 'TeacherPapers',
        component: () => import('../views/teacher/TeacherPapers.vue'),
        meta: { title: '审查论文', role: 'teacher', menu: '/teacher/papers' }
      },
      {
        path: 'teacher/grouping',
        name: 'TeacherGrouping',
        component: () => import('../views/teacher/TeacherGrouping.vue'),
        meta: { title: '分组与分等级', role: 'teacher', menu: '/teacher/grouping' }
      },
      {
        path: 'teacher/assistant',
        name: 'TeacherAssistant',
        component: () => import('../views/teacher/TeacherAssistant.vue'),
        meta: { title: '评阅助手', role: 'teacher', menu: '/teacher/assistant' }
      },
      {
        // 教师端「论文库」已合并进「审查论文」，保留重定向兼容旧入口
        path: 'teacher/library',
        redirect: '/teacher/papers'
      },
      {
        path: 'teacher/report/:id?',
        name: 'TeacherReview',
        component: () => import('../views/teacher/TeacherReview.vue'),
        meta: { title: '评阅意见', role: 'teacher', menu: '/teacher/report' }
      },

      /* ===================== 管理人员 ===================== */
      {
        path: 'admin/dashboard',
        name: 'AdminDashboard',
        component: () => import('../views/admin/AdminDashboard.vue'),
        meta: { title: '管理台', role: 'admin', menu: '/admin/dashboard' }
      },
      {
        path: 'admin/library',
        name: 'AdminLibrary',
        component: () => import('../views/PapersLibrary.vue'),
        meta: { title: '论文库', role: 'admin', menu: '/admin/library' }
      },
      {
        path: 'admin/standards',
        name: 'AdminStandards',
        component: () => import('../views/admin/Standards.vue'),
        meta: { title: '评价标准与模板', role: 'admin', menu: '/admin/standards' }
      },
      {
        path: 'admin/roles',
        name: 'AdminRoles',
        component: () => import('../views/admin/RoleManagement.vue'),
        meta: { title: '角色与权限', role: 'admin', menu: '/admin/roles' }
      }
    ]
  },
  // 未知路径统一回到首页（再由守卫按登录态 / 角色分发）
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

// 登录守卫 + 角色守卫：未登录先去登录页；已登录只能访问本角色的工作台
router.beforeEach((to) => {
  initAuth()
  const role = auth.user?.role
  const validUser = !!auth.user && !!ROLE_NAMES[role]

  // 本地缓存损坏或角色非法：清理登录态，避免在登录页与首页之间循环跳转
  if (auth.user && !validUser) {
    logout()
    return { path: '/login', replace: true }
  }

  if (to.meta.public) {
    if (validUser && to.path === '/login') return { path: roleHome(role), replace: true }
    return true
  }
  if (!validUser) {
    return { path: '/login', replace: true }
  }
  const home = roleHome(role)
  if (to.path === '/') return { path: home, replace: true }
  if (to.meta.role && to.meta.role !== role) return { path: home, replace: true }
  if (!to.meta.role && !to.meta.anyRole) return { path: home, replace: true }
  return true
})

router.afterEach((to) => {
  const base = '湖南师范大学 · 本科毕业论文评测平台'
  document.title = to.path === '/login' ? `登录 · ${base}` : to.meta.title ? `${to.meta.title} · ${base}` : base
})

export default router