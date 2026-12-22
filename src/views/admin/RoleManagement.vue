<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>角色与权限</h2>
        <div class="sub">三类角色的职责范围与权限点；账号启停状态实时同步到后端，停用后该账号将无法登录</div>
      </div>
    </div>

    <!-- 角色权限卡片 -->
    <div class="role-grid">
      <div v-for="r in ROLES" :key="r.key" class="panel role-card">
        <div class="role-head">
          <div class="role-icon"><el-icon :size="20"><component :is="r.icon" /></el-icon></div>
          <div>
            <div class="role-name">{{ r.name }}</div>
            <div class="role-home">主大厅：{{ r.home }}</div>
          </div>
        </div>
        <div class="role-duty">{{ r.duty }}</div>
        <ul class="perm-list">
          <li v-for="p in r.perms" :key="p"><el-icon><CircleCheck /></el-icon><span>{{ p }}</span></li>
        </ul>
      </div>
    </div>

    <!-- 账号列表 -->
    <div class="panel">
      <div class="panel-title">
        <span>账号列表</span>
        <span class="extra">共 {{ accounts.length }} 个账号{{ isLocal ? ' · 本地演示模式（后端未连接）' : ' · 已连接后端' }}</span>
      </div>
      <el-table :data="accounts" style="width: 100%">
        <el-table-column prop="username" label="登录账号" width="150" />
        <el-table-column prop="realName" label="姓名" width="120" />
        <el-table-column label="角色" width="110">
          <template #default="{ row }">
            <el-tag size="small" effect="light" round>{{ ROLE_NAMES[row.role] }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="college" label="学院 / 部门" min-width="180" />
        <el-table-column prop="extra" label="身份说明" min-width="150" />
        <el-table-column label="状态" width="150" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.enabled !== false"
              :loading="switching[row.username] === true"
              active-text="启用"
              inactive-text="停用"
              @change="(v) => toggleAccount(row, v)"
            />
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { CircleCheck } from '@element-plus/icons-vue'
import { LOCAL_USERS, ROLE_NAMES } from '../../store/auth'
import { api } from '../../api'

const STORAGE_KEY = 'thesis_eval_account_status_v1'

const ROLES = [
  {
    key: 'student',
    name: '学生',
    icon: 'User',
    home: '学生工作台',
    duty: '上传本人论文并查看审阅状态，以只读方式查看论文原文（类似文档查看器，不可编辑）。',
    perms: ['上传本人论文', '查看本人论文与审阅状态', '只读查看原文（翻页、搜索、缩放、下载）']
  },
  {
    key: 'teacher',
    name: '教师',
    icon: 'Avatar',
    home: '教师评阅工作台',
    duty: '查阅已完成评测的论文及报告，确认、更正或补充意见，作最终评阅和评优决定。',
    perms: ['查看已完成评测的评阅论文', '查阅评测报告与评价依据', '填写 / 修改评阅意见与结论', '推荐优秀论文', '使用评阅助手联动工作台数据']
  },
  {
    key: 'admin',
    name: '管理人员',
    icon: 'Setting',
    home: '管理工作台',
    duty: '维护学校或院系的评价标准与合格线，管理角色权限与账号状态，查看论文库。',
    perms: ['维护质量评价标准与权重', '维护格式检查项与合格线', '管理角色与账号启用 / 停用', '查看论文库与评测概览']
  }
]

// 本地演示模式的账号启停状态（后端不可用时降级使用）
const statusMap = reactive({})
try {
  const raw = localStorage.getItem(STORAGE_KEY)
  const saved = raw ? JSON.parse(raw) : null
  if (saved && typeof saved === 'object' && !Array.isArray(saved)) Object.assign(statusMap, saved)
} catch (e) {
  /* 本地缓存损坏时忽略 */
}

const accounts = ref([])
const isLocal = ref(false)
const switching = reactive({})

function loadLocalAccounts() {
  accounts.value = LOCAL_USERS.map((u) => ({
    id: null,
    username: u.username,
    realName: u.realName,
    role: u.role,
    college: u.college,
    extra: u.extra,
    enabled: statusMap[u.username] !== false
  }))
}

function normalizeAccounts(list) {
  return list
    .filter((u) => u && u.username)
    .map((u) => ({
      id: u.id,
      username: u.username,
      realName: u.realName || '',
      role: u.role,
      college: u.college || '',
      extra: u.extra || '',
      enabled: u.enabled !== false
    }))
}

/** 从后端加载账号列表；失败时退回本地演示账号 */
async function loadAccounts() {
  try {
    const list = await api.getUsers()
    if (!Array.isArray(list)) throw new Error('INVALID_USERS')
    accounts.value = normalizeAccounts(list)
    isLocal.value = false
  } catch (e) {
    loadLocalAccounts()
    isLocal.value = true
  }
}

async function toggleAccount(row, enabled) {
  const next = !!enabled
  const prev = row.enabled !== false
  if (next === prev || switching[row.username]) return

  if (isLocal.value || row.id == null) {
    row.enabled = next
    statusMap[row.username] = next
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(statusMap))
    } catch (e) {
      /* ignore */
    }
    ElMessage.success(`已${next ? '启用' : '停用'}账号 ${row.username}（本地演示模式）`)
    return
  }

  switching[row.username] = true
  try {
    const updated = await api.setUserEnabled(row.id, next)
    const actual = updated && updated.enabled !== undefined ? updated.enabled !== false : next
    row.enabled = actual
    if (actual !== next) {
      ElMessage.warning('后端未按预期更新账号状态，请刷新后重试')
      return
    }
    ElMessage.success(`已${next ? '启用' : '停用'}账号 ${row.username}，并同步到后端`)
  } catch (e) {
    ElMessage.error(e?.message || `操作失败，账号 ${row.username} 状态未改变`)
  } finally {
    switching[row.username] = false
  }
}

onMounted(loadAccounts)
</script>

<style scoped>
.role-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 16px;
}
.role-card { padding: 18px 20px; }
.role-head { display: flex; align-items: center; gap: 12px; margin-bottom: 10px; }
.role-icon {
  width: 42px;
  height: 42px;
  border-radius: 10px;
  background: #eceffe;
  color: #3d5cff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.role-name { font-size: 16px; font-weight: 700; color: #172c54; }
.role-home { font-size: 12px; color: var(--text-sub); margin-top: 2px; }
.role-duty { font-size: 13px; color: #5d6c8b; line-height: 1.7; margin-bottom: 10px; }
.perm-list { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 6px; }
.perm-list li { display: flex; align-items: center; gap: 6px; font-size: 13px; color: #2b3954; }
.perm-list .el-icon { color: #3d5cff; }

@media (max-width: 1100px) {
  .role-grid { grid-template-columns: minmax(0, 1fr); }
}
</style>