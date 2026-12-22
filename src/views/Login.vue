<template>
  <div class="login-page">
    <!-- 左侧：沉浸式品牌区 -->
    <section class="panel-left">
      <div class="grid-overlay"></div>
      <div class="orb orb-1"></div>
      <div class="orb orb-2"></div>
      <div class="pages" aria-hidden="true">
        <span class="page p1"></span>
        <span class="page p2"></span>
        <span class="page p3"></span>
      </div>

      <div class="brand-block">
        <div class="brand">
          <div class="brand-logo">
            <img :src="HNNU_LOGO" alt="湖南师范大学校徽" />
          </div>
          <div class="brand-name">湖南师范大学<span class="brand-dot">·</span>信息科学与工程学院</div>
        </div>

        <h1 class="headline">专注本科计算机专业毕业论文<br />质量与格式评测</h1>

      </div>
    </section>

    <!-- 右侧：简洁登录表单 -->
    <section class="panel-right">
      <div class="form-box">
        <h2 class="form-title">欢迎登录</h2>

        <div class="role-switch" role="tablist" aria-label="选择登录角色">
          <button
            v-for="r in ROLE_OPTIONS"
            :key="r.key"
            type="button"
            role="tab"
            :aria-selected="form.role === r.key"
            class="role-btn"
            :class="{ active: form.role === r.key }"
            @click="selectRole(r.key)"
          >
            {{ r.name }}
          </button>
        </div>

        <div class="field">
          <label :for="`login-account-${form.role}`">{{ current.accountLabel }}</label>
          <el-input
            :id="`login-account-${form.role}`"
            v-model="form.username"
            size="large"
            :placeholder="current.accountPlaceholder"
            clearable
            autocomplete="username"
            @keyup.enter="onSubmit"
          />
        </div>

        <div class="field">
          <label for="login-password">密码</label>
          <el-input
            id="login-password"
            v-model="form.password"
            size="large"
            type="password"
            show-password
            placeholder="请输入密码"
            autocomplete="current-password"
            @keyup.enter="onSubmit"
          />
        </div>

        <div v-if="errorMsg" class="login-error">
          <el-icon><WarningFilled /></el-icon>
          <span>{{ errorMsg }}</span>
        </div>

        <button type="button" class="login-btn" :disabled="loading" @click="onSubmit">
          <span v-if="!loading">登 录</span>
          <span v-else class="loading-text"><span class="spinner"></span>登录中…</span>
        </button>

        <div class="demo-line">
          <span>演示{{ current.accountLabel }}：<b>{{ current.demo.username }}</b>　密码：<b>{{ current.demo.password }}</b></span>
          <button type="button" class="fill-link" @click="fillDemo">一键填入</button>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { WarningFilled } from '@element-plus/icons-vue'
import HNNU_LOGO from '../assets/hnnu-logo.png'
import { ROLE_OPTIONS, login, roleHome } from '../store/auth'

const router = useRouter()
const loading = ref(false)
const errorMsg = ref('')

const form = reactive({
  role: 'student',
  username: '',
  password: ''
})

const current = computed(() => ROLE_OPTIONS.find((r) => r.key === form.role) || ROLE_OPTIONS[0])

function selectRole(key) {
  if (form.role === key) return
  form.role = key
  form.username = ''
  form.password = ''
  errorMsg.value = ''
}

function fillDemo() {
  form.username = current.value.demo.username
  form.password = current.value.demo.password
  errorMsg.value = ''
}

async function onSubmit() {
  if (loading.value) return
  errorMsg.value = ''
  loading.value = true
  try {
    const user = await login({ username: form.username, password: form.password, role: form.role })
    ElMessage.success(`欢迎，${user.realName}（${user.roleName}）`)
    router.replace(roleHome(user.role))
  } catch (e) {
    errorMsg.value = (e && e.message) || '登录失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  display: flex;
  min-height: 100%;
  height: 100%;
  background: #fff;
}

/* ================= 左侧品牌区 ================= */
.panel-left {
  position: relative;
  flex: 0 0 56%;
  max-width: 56%;
  overflow: hidden;
  display: flex;
  align-items: center;
  padding: 56px 64px;
  color: #fff;
  background:
    radial-gradient(120% 90% at 88% 8%, rgba(96, 140, 255, 0.20), transparent 55%),
    linear-gradient(155deg, #173d86 0%, #14316d 40%, #112554 76%, #0e1241 100%);
}

.grid-overlay {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.05) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.05) 1px, transparent 1px);
  background-size: 58px 58px;
  -webkit-mask-image: radial-gradient(120% 100% at 30% 40%, #000 20%, transparent 78%);
  mask-image: radial-gradient(120% 100% at 30% 40%, #000 20%, transparent 78%);
  pointer-events: none;
}

.orb {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}
.orb-1 {
  width: 460px;
  height: 460px;
  right: -150px;
  top: -140px;
  border: 1px solid rgba(255, 255, 255, 0.14);
  box-shadow: inset 0 0 0 42px rgba(255, 255, 255, 0.025);
}
.orb-2 {
  width: 300px;
  height: 300px;
  left: -110px;
  bottom: -90px;
  border: 1px dashed rgba(255, 255, 255, 0.16);
}

/* 右下角抽象书页线条 */
.pages {
  position: absolute;
  right: 5%;
  bottom: -46px;
  width: 300px;
  height: 260px;
  pointer-events: none;
}
.page {
  position: absolute;
  display: block;
  border-radius: 18px;
  transform-origin: bottom left;
  background: linear-gradient(160deg, rgba(255, 255, 255, 0.1), rgba(255, 255, 255, 0.02));
  border: 1px solid rgba(255, 255, 255, 0.16);
}
.p1 {
  inset: 0;
  transform: rotate(-14deg);
}
.p2 {
  inset: 0;
  transform: rotate(-27deg) translate(14px, 8px);
  opacity: 0.7;
}
.p3 {
  inset: 0;
  transform: rotate(-40deg) translate(30px, 12px);
  opacity: 0.42;
}

.brand-block {
  position: relative;
  z-index: 2;
  max-width: 560px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 34px;
}

.brand-logo {
  width: 44px;
  height: 44px;
  border-radius: 50%;
  background: #fff;
  overflow: hidden;
  flex-shrink: 0;
  box-shadow: 0 4px 14px rgba(0, 0, 0, 0.28);
}
.brand-logo img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.brand-name {
  font-size: 17px;
  font-weight: 600;
  letter-spacing: 1px;
  white-space: nowrap;
}
.brand-dot {
  margin: 0 8px;
  opacity: 0.85;
}

.headline {
  margin: 0 0 18px;
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', 'SimSun', serif;
  font-size: 40px;
  font-weight: 700;
  line-height: 1.4;
  letter-spacing: 2px;
  color: #fff;
}

.subline {
  margin: 0 0 34px;
  font-size: 15px;
  line-height: 1.8;
  color: rgba(255, 255, 255, 0.78);
  letter-spacing: 0.4px;
}

.points {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 13px;
}
.points li {
  position: relative;
  padding-left: 18px;
  font-size: 13.5px;
  color: rgba(255, 255, 255, 0.82);
  letter-spacing: 0.5px;
}
.points li::before {
  content: '';
  position: absolute;
  left: 0;
  top: 50%;
  width: 6px;
  height: 6px;
  margin-top: -3px;
  border-radius: 50%;
  background: #c9d8f7;
  box-shadow: 0 0 0 3px rgba(255, 255, 255, 0.14);
}

/* ================= 右侧表单区 ================= */
.panel-right {
  flex: 1 1 44%;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 48px;
  background: #f6f7f9;
}

.form-box {
  width: 100%;
  max-width: 372px;
}

.form-title {
  margin: 0 0 26px;
  font-size: 28px;
  font-weight: 700;
  color: #14203a;
  letter-spacing: 1px;
}

/* 角色分段选择 */
.role-switch {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 4px;
  padding: 4px;
  margin-bottom: 22px;
  border-radius: 12px;
  background: #eef1f8;
}
.role-btn {
  height: 38px;
  border: none;
  border-radius: 9px;
  background: transparent;
  color: #66748f;
  font-family: inherit;
  font-size: 13.5px;
  font-weight: 500;
  cursor: pointer;
  transition: background 0.18s ease, color 0.18s ease, box-shadow 0.18s ease;
}
.role-btn:hover {
  color: #253653;
}
.role-btn.active {
  background: #fff;
  color: var(--brand);
  font-weight: 600;
  box-shadow: 0 2px 8px rgba(27, 67, 152, 0.14);
}

.field {
  margin-bottom: 16px;
}
.field label {
  display: block;
  margin-bottom: 7px;
  font-size: 13px;
  font-weight: 500;
  color: #2b3954;
}
.field :deep(.el-input__wrapper) {
  height: 46px;
  border-radius: 11px;
  padding: 0 14px;
  background: #ffffff;
  box-shadow: 0 0 0 1px #e2e7f0 inset;
  transition: box-shadow 0.18s ease, background 0.18s ease;
}
.field :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #b8c7e6 inset;
}
.field :deep(.el-input__wrapper.is-focus) {
  background: #fff;
  box-shadow: 0 0 0 1.5px var(--brand) inset;
}
.field :deep(.el-input__inner) {
  font-size: 14px;
  color: #14203a;
}
.field :deep(.el-input__inner::placeholder) {
  color: #a7b2c6;
}

.login-error {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  margin-bottom: 14px;
  padding: 8px 11px;
  border-radius: 9px;
  background: #fdecec;
  border: 1px solid #f5c4c6;
  color: #a3151b;
  font-size: 12.5px;
  line-height: 1.6;
}
.login-error .el-icon {
  margin-top: 3px;
  flex-shrink: 0;
}

.login-btn {
  width: 100%;
  height: 46px;
  margin-top: 6px;
  border: none;
  border-radius: 11px;
  background: linear-gradient(90deg, #1b4398, #22499f);
  color: #fff;
  font-family: inherit;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 4px;
  cursor: pointer;
  box-shadow: 0 8px 20px rgba(27, 67, 152, 0.24);
  transition: transform 0.15s ease, box-shadow 0.15s ease, opacity 0.15s ease;
}
.login-btn:hover {
  box-shadow: 0 10px 24px rgba(27, 67, 152, 0.32);
}
.login-btn:active {
  transform: translateY(1px);
}
.login-btn:disabled {
  opacity: 0.75;
  cursor: not-allowed;
}

.loading-text {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  letter-spacing: 1px;
}
.spinner {
  width: 14px;
  height: 14px;
  border-radius: 50%;
  border: 2px solid rgba(255, 255, 255, 0.45);
  border-top-color: #fff;
  animation: spin 0.8s linear infinite;
}
@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.demo-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 16px;
  font-size: 12px;
  color: #7d8aa3;
}
.demo-line b {
  color: var(--brand);
  font-weight: 600;
}
.fill-link {
  border: none;
  background: transparent;
  padding: 0;
  color: var(--brand);
  font-family: inherit;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}
.fill-link:hover {
  text-decoration: underline;
}

/* ================= 响应式 ================= */
@media (max-width: 1000px) {
  .panel-left {
    flex-basis: 50%;
    max-width: 50%;
    padding: 40px 40px;
  }
  .headline {
    font-size: 32px;
  }
}

@media (max-width: 820px) {
  .login-page {
    flex-direction: column;
    height: auto;
    min-height: 100%;
  }
  .panel-left {
    flex: none;
    max-width: none;
    padding: 28px 22px 26px;
  }
  .brand {
    margin-bottom: 16px;
    gap: 10px;
  }
  .brand-logo {
    width: 36px;
    height: 36px;
  }
  .brand-name {
    font-size: 16px;
  }
  .headline {
    font-size: 20px;
    margin-bottom: 0;
    letter-spacing: 0.5px;
  }
  .brand-name {
    font-size: 13px;
    letter-spacing: 0;
  }
  .brand-dot {
    margin: 0 4px;
  }
  .subline {
    margin-bottom: 0;
    font-size: 13px;
  }
  .points,
  .pages,
  .orb-2 {
    display: none;
  }
  .panel-right {
    flex: 1;
    padding: 26px 22px 34px;
    align-items: flex-start;
  }
  .form-box {
    max-width: 420px;
    margin: 0 auto;
  }
  .form-title {
    font-size: 24px;
  }
}
</style>