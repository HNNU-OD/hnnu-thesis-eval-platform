/**
 * 角色数据范围（最小可工作单元）
 * - 学生：只看本人（学号 = 当前登录账号）的论文
 * - 教师：只看已完成评测、可进入评阅的论文
 * - 管理人员：不直接处理论文
 */
import { state } from './papers'
import { auth } from './auth'

/** 当前学生本人的论文（未登录或学号缺失时返回空列表） */
export function myPapers() {
  const no = auth.user?.userNo || auth.user?.username || ''
  if (!no || !Array.isArray(state.papers)) return []
  return state.papers.filter((p) => p && p.studentNo === no)
}

/** 教师可评阅的论文（评测完成） */
export function reviewablePapers() {
  if (!Array.isArray(state.papers)) return []
  return state.papers.filter((p) => p && p.status === 'done')
}