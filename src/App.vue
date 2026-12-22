<template>
  <router-view v-slot="{ Component }">
    <transition name="root-fade" mode="out-in">
      <component :is="Component" />
    </transition>
  </router-view>
</template>

<script setup>
// 根组件：应用启动时尝试连接后端加载论文、评阅记录与评测标准；后端未启动会自动使用本地模拟数据
import { onMounted } from 'vue'
import { state, initPapers } from './store/papers'
import { loadReviews } from './store/reviews'
import { loadSettings } from './store/settings'
import { loadPrefs } from './store/prefs'

// 界面偏好需在首屏渲染前同步加载，避免侧栏默认折叠状态闪动
loadPrefs()

onMounted(async () => {
  await initPapers()
  // 后端不可用时不再额外发起必然失败的评阅 / 标准请求，减少无谓的网络与超时等待
  if (state.backend) {
    loadReviews()
    loadSettings()
  }
})
</script>

<style>
/* 顶层页面切换（如主界面 ↔ 设置 / 登录 / 论文查看）统一柔和淡入淡出 */
/* 仅做短促淡入淡出，不对整页做位移/缩放，避免大页面切换时重绘卡顿 */
.root-fade-enter-active {
  transition: opacity 0.16s ease;
}
.root-fade-leave-active {
  transition: opacity 0.1s ease;
}
.root-fade-enter-from,
.root-fade-leave-to {
  opacity: 0;
}
</style>