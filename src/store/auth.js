/**
 * 登录态与角色：登录时选择角色（学生 / 教师 / 管理人员），账号角色必须一致。
 * - 优先调用后端 /api/auth/login 校验（BCrypt 密码，账号存于 MySQL t_user 表）
 * - 后端不可达时（如在线静态预览）降级使用内置演示账号，方便展示登录流程
 * - 登录成功后用户信息保存到 localStorage，刷新页面仍保持登录
 */
import { reactive } from 'vue'
import { api } from '../api'

const STORAGE_KEY = 'thesis_eval_auth_v1'

export const ROLE_OPTIONS = [
  {
    key: 'student',
    name: '学生',
    desc: '上传本人论文，查看提交与审阅状态，并以只读方式查看论文原文',
    icon: 'User',
    accountLabel: '学号',
    accountPlaceholder: '请输入学号',
    demo: { username: '2022080101', password: '123456' }
  },
  {
    key: 'teacher',
    name: '教师',
    desc: '查阅负责评阅的论文及报告，确认、更正或补充意见，作最终评阅和评优决定',
    icon: 'Avatar',
    accountLabel: '工号',
    accountPlaceholder: '请输入工号',
    demo: { username: 'T1001', password: '123456' }
  },
  {
    key: 'admin',
    name: '管理人员',
    desc: '维护学校或院系的模板、评价标准及适用范围，管理角色权限',
    icon: 'Setting',
    accountLabel: '账号',
    accountPlaceholder: '请输入管理员账号',
    demo: { username: 'admin', password: '123456' }
  }
]

export const ROLE_NAMES = { student: '学生', teacher: '教师', admin: '管理人员' }

// 各角色专属的主大厅（工作台）路径：三个角色各自独立的一套页面，互不共用
export const ROLE_HOME = {
  student: '/student/dashboard',
  teacher: '/teacher/dashboard',
  admin: '/admin/dashboard'
}

/** 取某角色的主大厅路径，未知角色回到登录页 */
export function roleHome(role) {
  return ROLE_HOME[role] || '/login'
}

// 后端不可达时使用的本地演示账号（与后端 DataInitializer 初始化的账号一致）
export const LOCAL_USERS = [
  { username: '2022080101', password: '123456', role: 'student', realName: '张明', userNo: '2022080101', college: '信息科学与工程学院', extra: '计算机科学与技术' },
  { username: 'T1001', password: '123456', role: 'teacher', realName: '李华', userNo: 'T1001', college: '信息科学与工程学院', extra: '副教授' },
  { username: 'admin', password: '123456', role: 'admin', realName: '教务管理员', userNo: 'A0001', college: '教务处', extra: '系统管理员' }
]

export const auth = reactive({
  user: null, // { id, username, realName, role, roleName, userNo, college, extra }
  token: '',
  backend: false, // 登录是否经过后端校验
  inited: false
})

/** 启动时从 localStorage 恢复登录态 */
export function initAuth() {
  if (auth.inited) return
  auth.inited = true
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) return
    const saved = JSON.parse(raw)
    // 防御：仅接受结构完整且角色合法的缓存，否则清除
    if (saved && typeof saved === 'object' && saved.user && typeof saved.user === 'object' && ROLE_NAMES[saved.user.role]) {
      auth.user = saved.user
      auth.token = typeof saved.token === 'string' ? saved.token : ''
      auth.backend = !!saved.backend
    } else {
      localStorage.removeItem(STORAGE_KEY)
    }
  } catch (e) {
    /* 忽略损坏的本地缓存 */
  }
}

function persist() {
  try {
    if (auth.user) {
      localStorage.setItem(STORAGE_KEY, JSON.stringify({ user: auth.user, token: auth.token, backend: auth.backend }))
    } else {
      localStorage.removeItem(STORAGE_KEY)
    }
  } catch (e) {
    /* ignore */
  }
}

/**
 * 登录：先请求后端校验；后端不可达时降级到本地演示账号。
 * @param {{username:string,password:string,role:string}} payload
 * @returns {Promise<object>} 登录用户信息
 */
export async function login({ username, password, role }) {
  const uname = (username || '').trim()
  const pwd = password || ''

  if (!uname) throw new Error('请输入账号')
  if (!pwd) throw new Error('请输入密码')
  if (!ROLE_NAMES[role]) throw new Error('请选择登录角色')

  try {
    const res = await api.login({ username: uname, password: pwd, role })
    auth.user = res.user
    auth.token = res.token || ''
    auth.backend = true
    persist()
    return auth.user
  } catch (e) {
    if (!e || !e.network) {
      // 后端在线但校验失败（账号/密码/角色错误）：直接返回后端提示
      throw new Error(e && e.message ? e.message : '登录失败')
    }
  }

  // 后端不可达：使用本地演示账号
  const u = LOCAL_USERS.find((x) => x.username === uname)
  if (!u || u.password !== pwd) {
    throw new Error('账号或密码错误')
  }
  if (u.role !== role) {
    throw new Error(`所选角色与账号身份不符，该账号属于「${ROLE_NAMES[u.role]}」`)
  }
  auth.user = {
    id: null,
    username: u.username,
    realName: u.realName,
    role: u.role,
    roleName: ROLE_NAMES[u.role],
    userNo: u.userNo,
    college: u.college,
    extra: u.extra
  }
  auth.token = 'local-' + Date.now()
  auth.backend = false
  persist()
  return auth.user
}

/** 退出登录：仅清除本地登录态（其他业务数据保持不变） */
export function logout() {
  auth.user = null
  auth.token = ''
  auth.backend = false
  persist()
}