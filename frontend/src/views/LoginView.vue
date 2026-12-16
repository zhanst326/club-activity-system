<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { homeForRole } from '@/router/roleRoutes'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const formRef = ref()
const loading = ref(false)
const form = reactive({ account: '', password: '' })
const rules = {
  account: [{ required: true, message: '请输入账号', trigger: 'blur' }, { max: 32, message: '账号最多32个字符', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }, { max: 72, message: '密码过长', trigger: 'blur' }],
}
async function submit() {
  if (loading.value || !(await formRef.value.validate().catch(() => false))) return
  loading.value = true
  try {
    const actor = await auth.signIn(form.account.trim(), form.password)
    form.password = ''
    ElMessage.success('登录成功')
    const next = route.query.next
    await router.replace(typeof next === 'string' && /^\/activity\/\d+$/.test(next) ? next : homeForRole(actor.role))
  } catch (error) {
    form.password = ''
    ElMessage.error(error.message || '登录失败，请检查账号和密码')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="login-page">
    <section class="intro">
      <div class="eyebrow">CAMPUS · CLUB · ACTIVITY</div>
      <h1>高校社团<br />活动管理系统</h1>
      <p>统一管理社团、校园活动、场地预约与第二课堂积分。</p>
      <div class="features"><span>社团管理</span><span>活动参与</span><span>校园服务</span></div>
    </section>
    <el-card class="login-card" shadow="never">
      <div class="card-label">P-01 · 用户登录</div>
      <h2>欢迎登录</h2>
      <p class="hint">使用预置校园模拟账号登录，系统将自动识别您的角色。</p>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
        <el-form-item label="账号" prop="account">
          <el-input v-model="form.account" placeholder="请输入校园模拟账号" autocomplete="username" maxlength="32" size="large" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="请输入密码" autocomplete="current-password" maxlength="72" size="large" />
        </el-form-item>
        <el-button type="primary" native-type="submit" size="large" :loading="loading" class="submit">登录系统</el-button>
      </el-form>
      <p class="footnote">本期使用模拟账号，不连接真实校园统一身份认证系统。</p>
    </el-card>
  </main>
</template>

<style scoped>
.login-page { min-height: 100vh; display: grid; grid-template-columns: minmax(0, 1fr) 420px; gap: 64px; align-items: center; max-width: 1160px; padding: 48px; margin: auto; }
.intro { border-left: 5px solid #3475ce; padding-left: 32px; }
.eyebrow { color: #3475ce; letter-spacing: 3px; font-size: 13px; font-weight: 700; }
h1 { font-size: clamp(32px, 5vw, 58px); margin: 22px 0; letter-spacing: 1px; line-height: 1.25; }
.intro p { font-size: 17px; color: #67768b; line-height: 1.8; }
.features { display: flex; gap: 12px; flex-wrap: wrap; margin-top: 24px; }
.features span { padding: 8px 14px; border: 1px solid #cbd9ed; border-radius: 6px; color: #40628e; }
.login-card { padding: 18px; border-radius: 14px; box-shadow: 0 18px 50px #17345b0e; }
.card-label { color: #3475ce; font-size: 13px; font-weight: 600; }
h2 { font-size: 28px; margin: 16px 0 8px; }
.hint, .footnote { color: #758396; font-size: 13px; line-height: 1.7; }
.hint { margin-bottom: 28px; }
.submit { width: 100%; margin-top: 8px; }
.footnote { margin: 24px 0 0; }
@media (max-width: 820px) { .login-page { grid-template-columns: 1fr; gap: 28px; padding: 24px; } .intro { padding-left: 18px; } }
</style>
