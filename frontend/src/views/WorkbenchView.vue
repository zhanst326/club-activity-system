<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()
const loading = ref(false)
const sections = {
  STUDENT: { title: '学生工作台', items: [['P-02 / P-03', '活动浏览与参与'], ['P-04', '个人中心与报名记录'], ['P-04-CREDIT', '第二课堂积分'], ['P-05', '社团展示'], ['P-09', '活动评价'], ['P-11', '站内消息']] },
  LEADER: { title: '社团负责人工作台', items: [['P-05', '社团资料与年审'], ['P-06', '活动管理与报名签到'], ['P-08', '场地预约'], ['P-09', '活动评价反馈'], ['P-10', '统计报表'], ['P-11', '站内消息']] },
  ADMIN: { title: '管理员工作台', items: [['P-05', '社团注册与年审审批'], ['P-07', '活动审批'], ['P-07-QUOTA', '名额调整审批'], ['P-08', '场地管理'], ['P-12', '积分纠错'], ['P-09', '评价反馈管理'], ['P-10', '统计报表'], ['P-11', '站内消息']] },
}
const section = computed(() => sections[auth.actor?.role])
async function signOut() {
  if (loading.value) return
  loading.value = true
  try {
    await auth.signOut()
    await router.replace('/login')
    ElMessage.success('已退出登录')
  } catch (error) {
    if (error.response?.status === 401) {
      auth.clear()
      await router.replace('/login')
    } else ElMessage.error(error.message || '退出失败，请重试')
  } finally { loading.value = false }
}
</script>

<template>
  <main v-if="section" class="workbench">
    <header class="topbar">
      <strong>高校社团活动管理系统</strong>
      <div class="identity"><span>{{ auth.actor.name }}</span><el-tag>{{ auth.actor.role }}</el-tag><el-button :loading="loading" @click="signOut">退出登录</el-button></div>
    </header>
    <section class="content">
      <div class="caption">MOD-01 · 已认证会话</div>
      <h1>{{ section.title }}</h1>
      <p>欢迎，{{ auth.actor.name }}。请选择下方业务功能。</p>
      <div class="tiles">
        <el-card v-if="auth.actor.role!=='STUDENT'" shadow="never" class="tile"><el-tag type="info" size="small">P-02</el-tag><h3>公开活动浏览</h3><el-button type="primary" @click="router.push('/activity-list')">浏览活动</el-button></el-card>
        <el-card v-for="item in section.items" :key="item[0]" shadow="never" class="tile">
          <el-tag type="info" size="small">{{ item[0] }}</el-tag>
          <h3>{{ item[1] }}</h3>
          <el-button v-if="item[0].includes('P-05')" type="primary" @click="router.push('/clubs')">进入社团管理</el-button>
          <el-button v-else-if="item[0].includes('P-08')" type="primary" @click="router.push('/venues')">进入场地管理</el-button>
          <el-button v-else-if="item[0].includes('P-02')" type="primary" @click="router.push('/activity-list')">浏览活动</el-button>
          <el-button v-else-if="item[0].includes('P-06')" type="primary" @click="router.push('/manage-activities')">进入活动管理</el-button>
          <el-button v-else-if="item[0]==='P-07-QUOTA'" type="primary" @click="router.push('/quota-approvals')">名额调整审批</el-button>
          <el-button v-else-if="item[0]==='P-04-CREDIT'" type="primary" @click="router.push('/my-credits')">我的积分</el-button>
          <el-button v-else-if="item[0]==='P-12'" type="primary" @click="router.push('/credit-corrections')">积分纠错</el-button>
          <el-button v-else-if="item[0].includes('P-04')" type="primary" @click="router.push('/my-registrations')">我的报名</el-button>
          <el-button v-else-if="item[0].includes('P-07')" type="primary" @click="router.push('/activity-approvals')">进入活动审批</el-button>
          <el-button v-else-if="item[0]==='P-09'" type="primary" @click="router.push('/reviews')">进入活动评价</el-button>
          <el-button v-else-if="item[0].includes('P-11')" type="primary" @click="router.push('/messages')">进入消息中心</el-button>
          <el-button v-else-if="item[0]==='P-10'" type="primary" @click="router.push('/reports')">查看统计报表</el-button>
          <span v-else class="muted">待开发</span>
        </el-card>
      </div>
    </section>
  </main>
</template>

<style scoped>
.topbar { background: white; border-bottom: 1px solid #dfe6ef; padding: 18px 32px; display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 12px; }
.identity { display: flex; align-items: center; gap: 12px; }
.content { max-width: 1120px; margin: auto; padding: 42px 28px; }
.caption { color: #3475ce; font-size: 13px; font-weight: 600; }
h1 { font-size: 32px; margin: 12px 0; }
p, .muted { color: #758396; }
.tiles { display: grid; grid-template-columns: repeat(auto-fit, minmax(235px, 1fr)); gap: 18px; margin-top: 28px; }
.tile { border-radius: 10px; }
h3 { margin: 16px 0; }
.muted { font-size: 13px; }
</style>
