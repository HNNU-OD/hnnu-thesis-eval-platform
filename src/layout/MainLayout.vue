<template>
  <el-container class="layout">
    <!-- 左侧导航（手机端隐藏，改用抽屉菜单） -->
    <el-aside v-if="!isMobile" :width="collapsed ? '76px' : '268px'" class="aside no-print" :class="{ collapsed }">
      <div class="logo" @click="go(homePath)">
        <div class="logo-badge"><img :src="HNNU_LOGO" alt="湖南师范大学校徽" /></div>
        <transition name="fade">
          <div v-if="!collapsed" class="logo-text">
            <div class="logo-title">湖南师范大学</div>
            <div class="logo-sub">本科毕业论文评测平台</div>
          </div>
        </transition>
      </div>

      <el-menu
        :default-active="activeMenu"
        :collapse="collapsed"
        :collapse-transition="false"
        router
        background-color="transparent"
        text-color="#4b5163"
        active-text-color="#ffffff"
        class="side-menu"
      >
        <el-menu-item v-for="item in menus" :key="item.path" :index="item.path">
          <el-icon><component :is="item.icon" /></el-icon>
          <template #title>{{ item.title }}</template>
        </el-menu-item>
      </el-menu>

      <!-- 左下角用户胶囊：点击向上展开账号菜单 -->
      <div class="side-foot" :class="{ mini: collapsed }">
        <el-popover
          v-model:visible="userPopVisible"
          :placement="collapsed ? 'right-end' : 'top-start'"
          :width="collapsed ? 220 : 224"
          trigger="click"
          popper-class="side-user-pop"
          :show-arrow="false"
          :offset="10"
        >
          <template #reference>
            <button class="side-user-pill" type="button" :title="auth.user?.realName || '未登录'">
              <span class="drawer-avatar">{{ avatarChar }}</span>
              <span v-if="!collapsed" class="su-info">
                <span class="su-name">{{ auth.user?.realName || '未登录' }}</span>
                <span class="su-role">{{ auth.user?.roleName || '' }} · {{ auth.user?.userNo || auth.user?.username || '—' }}</span>
              </span>
              <el-icon v-if="!collapsed" class="su-arrow"><ArrowDown /></el-icon>
            </button>
          </template>

          <div class="um-card">
            <div class="um-head">
              <span class="drawer-avatar">{{ avatarChar }}</span>
              <div class="um-who">
                <b>{{ auth.user?.realName || '未登录' }}</b>
                <span>{{ auth.user?.roleName || '' }}<template v-if="auth.user?.college"> · {{ auth.user.college }}</template></span>
              </div>
            </div>
            <div class="um-divider"></div>
            <button class="um-item" type="button" @click="onUserMenu('profile')">
              <el-icon><User /></el-icon>个人资料
            </button>
            <button class="um-item" type="button" @click="onUserMenu('settings')">
              <el-icon><Setting /></el-icon>设置
            </button>
            <button v-if="auth.user?.role === 'admin'" class="um-item" type="button" @click="onUserMenu('standards')">
              <el-icon><Setting /></el-icon>评价标准与模板
            </button>
            <button class="um-item" type="button" @click="onUserMenu('reset')">
              <el-icon><RefreshLeft /></el-icon>重置演示数据
            </button>
            <div class="um-divider"></div>
            <button class="um-item danger" type="button" @click="onUserMenu('logout')">
              <el-icon><SwitchButton /></el-icon>退出登录
            </button>
          </div>
        </el-popover>
      </div>

      </el-aside>

    <el-container class="right">
      <!-- 顶部栏 -->
      <el-header class="header no-print" height="60px">
        <div class="header-left">
          <el-button class="mobile-menu-btn" text circle @click="drawerVisible = true">
            <el-icon :size="20"><Menu /></el-icon>
          </el-button>
          <el-button v-if="!isMobile" text circle @click="collapsed = !collapsed">
            <el-icon :size="18"><Fold v-if="!collapsed" /><Expand v-else /></el-icon>
          </el-button>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: homePath }">首页</el-breadcrumb-item>
            <el-breadcrumb-item>{{ currentTitle }}</el-breadcrumb-item>
          </el-breadcrumb>
        </div>
        </el-header>

      <!-- 内容区 -->
      <el-main class="main">
        <router-view v-slot="{ Component }">
          <component :is="Component" :key="$route.fullPath" />
        </router-view>
      </el-main>
    </el-container>

    <!-- 手机端抽屉菜单：悬浮圆角浅色面板 -->
    <el-drawer
      v-model="drawerVisible"
      direction="ltr"
      size="min(300px, 78vw)"
      :with-header="false"
      class="mobile-drawer no-print"
      modal-class="mobile-drawer-modal"
    >
      <div class="drawer-aside">
        <div class="logo drawer-logo" @click="go(homePath)">
          <div class="logo-badge"><img :src="HNNU_LOGO" alt="湖南师范大学校徽" /></div>
          <div class="logo-text">
            <div class="logo-title">湖南师范大学</div>
            <div class="logo-sub">本科毕业论文评测平台</div>
          </div>
        </div>

        <div class="drawer-section-lb">导航菜单</div>
        <el-menu
          :default-active="activeMenu"
          router
          background-color="transparent"
          text-color="#4b5163"
          active-text-color="#ffffff"
          class="drawer-menu"
          @select="drawerVisible = false"
        >
          <el-menu-item v-for="item in menus" :key="item.path" :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <template #title>{{ item.title }}</template>
          </el-menu-item>
        </el-menu>

        <div class="drawer-foot">
          <div class="drawer-user">
            <span class="drawer-avatar">{{ avatarChar }}</span>
            <div class="drawer-user-info">
              <div class="drawer-user-name">
                {{ auth.user?.realName || '未登录' }}
                <span class="drawer-role">{{ auth.user?.roleName || '' }}</span>
              </div>
              <div class="drawer-user-sub">
                {{ auth.user?.userNo || auth.user?.username || '—' }}<template v-if="auth.user?.college"> · {{ auth.user.college }}</template>
              </div>
            </div>
          </div>
          <button class="drawer-logout drawer-setting" type="button" @click="go('/settings')">
            <el-icon><Setting /></el-icon>设置
          </button>
          <button class="drawer-logout" type="button" @click="onDrawerLogout">
            <el-icon><SwitchButton /></el-icon>退出登录
          </button>
        </div>
      </div>
    </el-drawer>
  </el-container>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowDown, Fold, Expand, Menu, SwitchButton } from '@element-plus/icons-vue'
import { resetPapers, state } from '../store/papers'
import { prefs } from '../store/prefs'
import { auth, logout, roleHome } from '../store/auth'
import HNNU_LOGO from '../assets/hnnu-logo.png'

const route = useRoute()
const router = useRouter()
const drawerVisible = ref(false)

// 界面偏好已在 App 挂载前同步加载
const collapsed = ref(prefs.defaultCollapse)

// 手机端（宽度 < 768）隐藏侧边栏，改用抽屉菜单
const isMobile = ref(typeof window !== 'undefined' && window.innerWidth < 768)
function onResize() {
  isMobile.value = window.innerWidth < 768
  if (!isMobile.value) drawerVisible.value = false
}
onMounted(() => window.addEventListener('resize', onResize))
onBeforeUnmount(() => window.removeEventListener('resize', onResize))

function go(path) {
  drawerVisible.value = false
  router.push(path)
}

function onDrawerLogout() {
  drawerVisible.value = false
  onUserCommand('logout')
}

// 左下角用户菜单
const userPopVisible = ref(false)
function onUserMenu(cmd) {
  userPopVisible.value = false
  if (cmd === 'settings') {
    router.push('/settings')
    return
  }
  if (cmd === 'profile') {
    const u = auth.user || {}
    ElMessageBox.alert(
`姓名：${u.realName || '—'}
账号：${u.username || '—'}
角色：${u.roleName || '—'}
学号 / 工号：${u.userNo || '—'}
学院 / 部门：${u.college || '—'}`,
      '个人资料',
      { confirmButtonText: '知道了', customClass: 'profile-alert-box' }
    ).catch(() => {})
    return
  }
  onUserCommand(cmd)
}

// 三个角色各自独立的菜单，互不共用
// 「论文查看」与「评阅意见」不再作为独立菜单项：分别从论文列表的「查看原文」「评阅」进入
const ROLE_MENUS = {
  student: [
    { path: '/student/dashboard', title: '工作台', icon: 'HomeFilled' },
    { path: '/student/upload', title: '上传论文', icon: 'UploadFilled' },
    { path: '/student/papers', title: '我的论文', icon: 'Files' }
  ],
  teacher: [
    { path: '/teacher/dashboard', title: '评阅工作台', icon: 'HomeFilled' },
    { path: '/teacher/upload', title: '上传论文', icon: 'UploadFilled' },
    { path: '/teacher/papers', title: '审查论文', icon: 'Reading' },
    { path: '/teacher/grouping', title: '分组与分等级', icon: 'DataAnalysis' },
    { path: '/teacher/assistant', title: '评阅助手', icon: 'MagicStick' }
  ],
  admin: [
    { path: '/admin/dashboard', title: '管理台', icon: 'HomeFilled' },
    { path: '/admin/library', title: '论文库', icon: 'Collection' },
    { path: '/admin/standards', title: '评价标准与模板', icon: 'Setting' },
    { path: '/admin/roles', title: '角色与权限', icon: 'UserFilled' }
  ]
}

const role = computed(() => auth.user?.role || 'student')
const homePath = computed(() => roleHome(role.value))
const menus = computed(() => ROLE_MENUS[role.value] || [])
const activeMenu = computed(() => route.meta.menu || route.path)

const currentTitle = computed(() => route.meta.title || '工作台')

const avatarChar = computed(() => {
  const name = auth.user?.realName || ''
  return name ? name.slice(0, 1) : '用'
})

function onUserCommand(cmd) {
  if (cmd === 'standards') {
    router.push('/admin/standards')
  } else if (cmd === 'reset') {
    ElMessageBox.confirm(
      state.backend ? '将重新从后端拉取论文数据，确定重置吗？' : '将清空本地上传记录并恢复 4 条示例论文，确定重置吗？',
      '重置演示数据',
      {
        type: 'warning',
        confirmButtonText: '确定重置',
        cancelButtonText: '取消'
      }
    )
      .then(async () => {
        try {
          await resetPapers()
          ElMessage.success(state.backend ? '已重新加载后端论文数据' : '已恢复示例数据')
        } catch (e) {
          ElMessage.error(e?.message || '重置失败，请稍后重试')
        }
      })
      .catch(() => {})
  } else if (cmd === 'logout') {
    ElMessageBox.confirm('确定退出当前账号吗？', '退出登录', {
      type: 'warning',
      confirmButtonText: '退出登录',
      cancelButtonText: '取消'
    })
      .then(() => {
        logout()
        router.replace('/login')
        ElMessage.success('已退出登录')
      })
      .catch(() => {})
  }
}
</script>

<style scoped>
.layout {
  height: 100%;
  background: var(--page-bg);
}

/* 侧边栏：悬浮圆角浅色面板（与移动端抽屉同一风格） */
.aside {
  margin: 10px 0 10px 10px;
  height: calc(100% - 20px);
  border-radius: 24px;
  background: #fbfbfe;
  border: 1px solid #eef0f6;
  box-shadow: 0 12px 32px rgba(23, 24, 29, 0.08);
  color: #17181d;
  display: flex;
  flex-direction: column;
  transition: none;
  overflow: hidden;
  flex-shrink: 0;
}

.logo {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 60px;
  padding: 0 14px;
  cursor: pointer;
  border-bottom: 1px solid rgba(255, 255, 255, 0.12);
  flex-shrink: 0;
}
.aside .logo {
  height: auto;
  padding: 16px 14px 12px;
  border-bottom: 1px solid #eef0f6;
}
.aside.collapsed .logo {
  justify-content: center;
  padding: 16px 0;
}

.logo-badge {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  overflow: hidden;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.28);
}
.aside .logo-badge {
  width: 40px;
  height: 40px;
  border: 1px solid #eceef5;
  box-shadow: 0 4px 10px rgba(23, 24, 29, 0.12);
}

.logo-badge img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.logo-text {
  white-space: nowrap;
}

.logo-title {
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.5px;
}
.aside .logo-title {
  color: #17181d;
  font-size: 15.5px;
  font-weight: 800;
  letter-spacing: 0.2px;
}

.logo-sub {
  font-size: 11px;
  color: #a9bbdf;
  margin-top: 2px;
}
.aside .logo-sub {
  color: #8b90a2;
}

.side-menu {
  border-right: none;
  background: transparent;
  flex: 1;
  padding: 8px 12px 10px;
  overflow-y: auto;
  min-height: 0;
}

.side-menu :deep(.el-menu-item) {
  height: 42px;
  line-height: 42px;
  padding: 0 12px !important;
  border-radius: 12px;
  margin-bottom: 3px;
  font-size: 13.5px;
  font-weight: 600;
  color: #4b5163;
  transition: background 0.15s ease, color 0.15s ease, transform 0.15s ease;
}
.side-menu :deep(.el-menu-item .el-icon) {
  width: 16px;
  margin-right: 10px;
  font-size: 16px;
  color: #8b90a2;
}
.side-menu :deep(.el-menu-item:active) {
  transform: scale(0.985);
}

.side-menu :deep(.el-menu-item.is-active) {
  background: #17181d;
  color: #fff;
  box-shadow: 0 8px 18px rgba(23, 24, 29, 0.16);
}
.side-menu :deep(.el-menu-item.is-active .el-icon) {
  color: #f6d97c;
}

.side-menu :deep(.el-menu-item:hover) {
  background: #f0f1f7;
  color: #17181d;
}
.side-menu :deep(.el-menu-item.is-active:hover) {
  background: #17181d;
  color: #fff;
}

/* 折叠态 */
.side-menu.el-menu--collapse {
  width: 100%;
  padding: 10px 8px;
}
.side-menu.el-menu--collapse :deep(.el-menu-item) {
  padding: 0 !important;
  justify-content: center;
}
.side-menu.el-menu--collapse :deep(.el-menu-item .el-icon) {
  margin-right: 0;
}
.side-menu.el-menu--collapse :deep(.el-menu-tooltip__trigger) {
  padding: 0;
  justify-content: center;
}

/* 左下角用户胶囊 + 向上弹出的账号菜单 */
.side-foot {
  flex-shrink: 0;
  margin: 8px 12px 12px;
}
.side-foot.mini {
  width: 44px;
  margin: 8px auto 10px;
}
.side-user-pill {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px 8px 8px;
  border-radius: 16px;
  border: 1px solid transparent;
  background: #f3f4f9;
  color: #17181d;
  font-family: inherit;
  cursor: pointer;
  text-align: left;
  transition: background 0.18s ease, border-color 0.18s ease, box-shadow 0.18s ease;
}
.side-user-pill:hover {
  background: #fff;
  border-color: #e6e9f4;
  box-shadow: 0 6px 16px rgba(23, 24, 29, 0.08);
}
.side-foot.mini .side-user-pill {
  width: 44px;
  height: 44px;
  padding: 0;
  justify-content: center;
}
.su-info {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1;
  line-height: 1.3;
}
.su-name {
  font-size: 13px;
  font-weight: 800;
  color: #17181d;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.su-role {
  margin-top: 2px;
  font-size: 11px;
  color: #8b90a2;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.su-arrow {
  font-size: 12px;
  color: #9aa0b2;
  flex-shrink: 0;
}

:global(.side-user-pop.el-popover.el-popper) {
  padding: 8px;
  border-radius: 18px;
  border: 1px solid #eceef5;
  box-shadow: 0 18px 44px rgba(23, 24, 29, 0.18);
  background: #fff;
}
.um-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 8px 10px;
}
.um-who { min-width: 0; }
.um-who b {
  display: block;
  font-size: 13.5px;
  font-weight: 800;
  color: #17181d;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.um-who span {
  display: block;
  margin-top: 2px;
  font-size: 11px;
  color: #8b90a2;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.um-divider {
  height: 1px;
  background: #eef0f6;
  margin: 4px 2px;
}
.um-item {
  width: 100%;
  height: 38px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 10px;
  border: none;
  border-radius: 10px;
  background: transparent;
  color: #2b2f3a;
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  text-align: left;
  transition: background 0.15s ease, color 0.15s ease;
}
.um-item .el-icon {
  font-size: 16px;
  color: #6b7280;
}
.um-item:hover { background: #f3f4f9; }
.um-item.danger { color: #d64545; }
.um-item.danger .el-icon { color: #d64545; }
.um-item.danger:hover { background: #fdeeee; }

:global(.profile-alert-box .el-message-box__message) {
  white-space: pre-line;
  line-height: 1.9;
}

/* 右侧 */
.right {
  min-width: 0;
  flex-direction: column;
}

.header {
  background: #fff;
  border-bottom: 1px solid #e3e9f7;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px;
}
/* 桌面端顶栏融入浅色背景，与悬浮侧栏一致 */
@media (min-width: 769px) {
  .header {
    background: transparent;
    border-bottom-color: transparent;
    padding: 0 22px;
  }
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 14px;
}

.main {
  padding: 0;
  overflow-y: auto;
  background: var(--page-bg);
}

.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.2s;
}
.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}

/* 手机端菜单按钮（桌面隐藏） */
.mobile-menu-btn {
  display: none;
}

/* 手机端抽屉：悬浮圆角浅色面板 */
:global(.mobile-drawer-modal) {
  background: rgba(23, 24, 29, 0.42) !important;
  backdrop-filter: blur(4px);
  -webkit-backdrop-filter: blur(4px);
}
:global(.el-drawer.mobile-drawer.ltr) {
  top: 10px;
  bottom: 10px;
  left: 10px;
  height: auto;
  border-radius: 24px;
  background: #fbfbfe;
  box-shadow: 0 18px 48px rgba(23, 24, 29, 0.24);
  overflow: hidden;
}
:global(.mobile-drawer .el-drawer__body) {
  padding: 0;
  overflow: hidden;
}
.drawer-aside {
  height: 100%;
  display: flex;
  flex-direction: column;
  background: #fbfbfe;
  color: #17181d;
  padding-bottom: env(safe-area-inset-bottom);
}
.drawer-logo {
  height: auto;
  padding: 18px 16px 14px;
  gap: 11px;
  border-bottom: 1px solid #eef0f6;
  flex-shrink: 0;
}
.drawer-logo .logo-badge {
  width: 40px;
  height: 40px;
  box-shadow: 0 4px 10px rgba(23, 24, 29, 0.12);
  border: 1px solid #eceef5;
}
.drawer-logo .logo-title {
  color: #17181d;
  font-size: 15.5px;
  font-weight: 800;
  letter-spacing: 0.2px;
}
.drawer-logo .logo-sub {
  color: #8b90a2;
  font-size: 11px;
  margin-top: 2px;
}
.drawer-section-lb {
  padding: 14px 18px 6px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 1px;
  color: #9aa0b2;
}
.drawer-menu {
  border-right: none;
  background: transparent;
  padding: 2px 10px;
  flex: 1;
  overflow-y: auto;
  min-height: 0;
}
.drawer-menu :deep(.el-menu-item) {
  height: 46px;
  line-height: 46px;
  padding: 0 14px !important;
  margin-bottom: 6px;
  border-radius: 14px;
  font-size: 14px;
  font-weight: 600;
  color: #4b5163;
  transition: background 0.18s ease, color 0.18s ease, transform 0.18s ease;
}
.drawer-menu :deep(.el-menu-item .el-icon) {
  width: 18px;
  margin-right: 10px;
  font-size: 17px;
  color: #8b90a2;
}
.drawer-menu :deep(.el-menu-item:hover) {
  background: #f0f1f7;
  color: #17181d;
}
.drawer-menu :deep(.el-menu-item:active) {
  transform: scale(0.985);
}
.drawer-menu :deep(.el-menu-item.is-active) {
  background: #17181d;
  color: #fff;
  box-shadow: 0 8px 18px rgba(23, 24, 29, 0.18);
}
.drawer-menu :deep(.el-menu-item.is-active .el-icon) {
  color: #f6d97c;
}
.drawer-foot {
  flex-shrink: 0;
  margin: 10px 12px 12px;
  padding: 12px;
  border-radius: 18px;
  background: #fff;
  border: 1px solid #eceef5;
  box-shadow: 0 6px 18px rgba(23, 24, 29, 0.05);
}
.drawer-user {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}
.drawer-avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  background: linear-gradient(135deg, #3d5cff, #17181d);
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.drawer-user-info {
  min-width: 0;
  flex: 1;
}
.drawer-user-name {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13.5px;
  font-weight: 700;
  color: #17181d;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.drawer-role {
  flex-shrink: 0;
  padding: 1px 7px;
  border-radius: 999px;
  background: #eceffe;
  color: #3d5cff;
  font-size: 10.5px;
  font-weight: 600;
  line-height: 17px;
}
.drawer-user-sub {
  margin-top: 3px;
  font-size: 11.5px;
  color: #8b90a2;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.drawer-logout {
  margin-top: 10px;
  width: 100%;
  height: 38px;
  border-radius: 12px;
  border: 1px solid #eceef5;
  background: #f7f8fc;
  color: #4b5163;
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  cursor: pointer;
  transition: background 0.18s ease, color 0.18s ease;
}
.drawer-logout:hover {
  background: #17181d;
  border-color: #17181d;
  color: #fff;
}
.drawer-logout.drawer-setting { margin-top: 10px; }
.drawer-logout.drawer-setting + .drawer-logout { margin-top: 8px; }
.drawer-logout.drawer-setting:hover {
  background: #f0f1f7;
  border-color: #dfe2ee;
  color: #17181d;
}

/* 手机端适配 */
@media (max-width: 768px) {
  .mobile-menu-btn {
    display: inline-flex;
  }
  .header {
    padding: 0 10px;
  }
  .header-right {
    gap: 8px;
  }
  .user-name {
    display: none;
  }
  .header-right .el-button--primary {
    padding: 8px 12px;
  }
}
</style>