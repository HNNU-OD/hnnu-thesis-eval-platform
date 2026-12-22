<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>我的论文</h2>
        <div class="sub">仅展示当前账号本人（{{ auth.user?.realName }} · {{ auth.user?.userNo }}）提交的论文与审阅状态</div>
      </div>
      <el-button type="primary" round :icon="UploadFilled" @click="$router.push('/student/upload')">上传论文</el-button>
    </div>

    <div class="panel">
      <el-table v-if="papers.length" :data="papers" style="width: 100%">
        <el-table-column label="论文题目" min-width="300">
          <template #default="{ row }">
            <div class="t-title">{{ row.title }}</div>
            <div class="muted">{{ row.major }} · 指导教师：{{ row.advisor || '待分配' }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="uploadTime" label="提交时间" width="160" />
        <el-table-column label="状态" width="120" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 'pending' ? 'info' : 'warning'" size="small" effect="light" round>
              {{ row.status === 'pending' ? '已提交' : '正在审阅' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push(`/reader/${row.id}`)">查看原文</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-else class="panel-body">
        <el-empty description="你还没有上传过论文">
          <el-button type="primary" round :icon="UploadFilled" @click="$router.push('/student/upload')">立即上传</el-button>
        </el-empty>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { UploadFilled } from '@element-plus/icons-vue'
import { auth } from '../../store/auth'
import { myPapers } from '../../store/scope'

// 学生端只展示提交与审阅状态，不展示任何评测结果
const papers = computed(() => myPapers())
</script>

<style scoped>
.t-title { font-weight: 500; line-height: 1.5; }
</style>