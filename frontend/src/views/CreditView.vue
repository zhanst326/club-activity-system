<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { homeForRole } from '@/router/roleRoutes'
import * as api from '@/api/credits'
const route = useRoute(), router = useRouter(), auth = useAuthStore()
const admin = computed(() => route.meta.creditMode === 'admin')
const loading = ref(false), saving = ref(false), terms = ref([]), semesterId = ref(null)
const activityId = ref(''), studentNo = ref(''), page = ref(1), size = 20
const result = ref({ items: [], total: 0, netPoints: 0 })
const error = ref(''), dialog = ref(false), selected = ref(null), kind = ref(''), reason = ref('')
const names = { BASE: '基础认定', SUPPLEMENT: '补记', REVERSAL: '冲正' }
const dt = value => value ? String(value).replace('T', ' ') : '—'
async function load(reset = false) {
  if (reset) page.value = 1
  if (admin.value && activityId.value.trim() && !/^[1-9]\d*$/.test(activityId.value.trim())) { ElMessage.warning('请输入正整数活动 ID'); return }
  loading.value = true; error.value = ''
  try {
    const params = { page: page.value, size }
    if (admin.value) {
      if (activityId.value.trim()) params.activityId = activityId.value.trim()
      if (studentNo.value.trim()) params.studentNo = studentNo.value.trim()
      result.value = await api.anomalies(params)
    } else {
      if (semesterId.value != null && semesterId.value !== '') params.semesterId = semesterId.value
      result.value = await api.mine(params)
    }
  } catch (e) { error.value = e.message || '查询失败'; result.value = { items: [], total: 0, netPoints: 0 } }
  finally { loading.value = false }
}
async function changePage(p) { page.value = p; await load() }
function open(row, action) { selected.value = row; kind.value = action; reason.value = ''; dialog.value = true }
async function submit() {
  if (saving.value || !selected.value || !reason.value.trim()) return
  saving.value = true
  try {
    const row = selected.value
    const data = await api.correct({ activityId: row.activityId, userId: row.userId, kind: kind.value,
      originalId: kind.value === 'REVERSAL' ? row.originalId : null, reason: reason.value.trim() })
    ElMessage.success(`纠错成功，记录编号 ${data.recordId}；${data.semesterId ? '所属学期' : '全部学期'}净积分 ${data.netPoints}`)
    dialog.value = false; await load()
  } catch (e) { ElMessage.error(e.message || '纠错失败') }
  finally { saving.value = false }
}
onMounted(async () => {
  if (!admin.value) {
    try { terms.value = await api.semesters() } catch (e) { ElMessage.error(e.message || '学期加载失败') }
  }
  await load()
})
</script>

<template>
  <main class="page">
    <header class="header"><div><small>MOD-06 · {{ admin ? 'P-12' : 'P-04' }}</small><h1>{{ admin ? '第二课堂积分纠错' : '我的第二课堂积分' }}</h1></div><el-button @click="router.push(homeForRole(auth.actor?.role))">返回工作台</el-button></header>
    <el-alert v-if="error" :title="error" type="error" :closable="false" show-icon />
    <el-card v-if="!admin" shadow="never" class="panel">
      <div class="filters"><el-select v-model="semesterId" placeholder="全部学期" clearable style="width: 240px" @change="load(true)"><el-option v-for="s in terms" :key="s.id" :label="s.name" :value="s.id" /></el-select><el-button @click="load(true)">刷新</el-button></div>
      <div class="total"><span>净积分（包含冲正变动）</span><strong>{{ result.netPoints ?? 0 }}</strong><span>分</span></div>
      <p class="hint">按活动开始日期归入学期；积分仅用于本系统，不等同于教务学分。</p>
      <el-table v-loading="loading" :data="result.items" empty-text="暂无积分记录">
        <el-table-column prop="title" label="活动" min-width="160" />
        <el-table-column label="活动时间" min-width="160"><template #default="{row}">{{ dt(row.startAt) }}</template></el-table-column>
        <el-table-column label="积分变动" width="100"><template #default="{row}"><span :class="row.points < 0 ? 'negative' : 'positive'">{{ row.points > 0 ? '+' : '' }}{{ row.points }}</span></template></el-table-column>
        <el-table-column label="类型" width="130"><template #default="{row}">{{ names[row.kind] }}<el-tag v-if="row.reversed" type="info" size="small">已冲正</el-tag></template></el-table-column>
        <el-table-column label="认定时间" min-width="165"><template #default="{row}">{{ dt(row.recognizedAt) }}</template></el-table-column>
        <el-table-column prop="originalId" label="原记录ID" width="100" />
        <el-table-column prop="reason" label="纠错理由" min-width="150" show-overflow-tooltip />
      </el-table>
    </el-card>
    <el-card v-else shadow="never" class="panel">
      <p class="hint">以下为已结项活动的认定及签到证据候选，不代表所有记录均存在异常。请核对后再纠错。</p>
      <div class="filters"><el-input v-model="activityId" placeholder="活动 ID（精确）" clearable style="width: 180px" /><el-input v-model="studentNo" maxlength="32" placeholder="学生账号（精确）" clearable style="width: 200px" /><el-button type="primary" @click="load(true)">查询证据</el-button></div>
      <el-table v-loading="loading" :data="result.items" empty-text="暂无符合条件的证据">
        <el-table-column prop="activityId" label="活动ID" width="90" />
        <el-table-column prop="title" label="活动" min-width="150" />
        <el-table-column prop="studentNo" label="账号" width="140" />
        <el-table-column prop="name" label="姓名" width="120" />
        <el-table-column prop="approvedPoints" label="批准积分" width="95" />
        <el-table-column label="签到证据" min-width="180"><template #default="{row}"><el-tag :type="row.eligible ? 'success' : 'info'">{{ row.eligible ? '有效' : '无有效证据' }}</el-tag><div>{{ dt(row.checkedAt) }}</div></template></el-table-column>
        <el-table-column label="认定情况" min-width="150"><template #default="{row}">{{ row.originalId == null ? '未认定' : `${names[row.originalKind]} ${row.originalPoints} 分` }}<el-tag v-if="row.reversed" type="info">已冲正</el-tag></template></el-table-column>
        <el-table-column prop="originalId" label="原记录ID" width="100" />
        <el-table-column label="操作" width="130"><template #default="{row}"><el-button v-if="row.originalId != null && !row.reversed" type="danger" link @click="open(row, 'REVERSAL')">冲正</el-button><el-button v-else-if="row.originalId == null && row.eligible" type="primary" link @click="open(row, 'SUPPLEMENT')">补记</el-button><span v-else>不可纠错</span></template></el-table-column>
      </el-table>
    </el-card>
    <el-pagination class="pagination" :current-page="page" :page-size="size" :total="result.total" layout="total, prev, pager, next" @current-change="changePage" />
    <el-dialog v-model="dialog" :title="kind === 'REVERSAL' ? '确认积分冲正' : '确认积分补记'" width="min(520px, 95vw)" :close-on-click-modal="false" :show-close="!saving" :close-on-press-escape="!saving">
      <template v-if="selected"><p>{{ selected.title }} · {{ selected.studentNo }}</p><p>积分变动：{{ kind === 'REVERSAL' ? -selected.originalPoints : selected.approvedPoints }} 分</p><p class="hint">操作只追加新记录，不覆盖原记录；理由将保留在积分明细中。</p></template>
      <el-input v-model="reason" type="textarea" :rows="4" maxlength="512" show-word-limit placeholder="必填：请输入核对证据后的纠错理由，不要填写敏感个人信息" :disabled="saving" />
      <template #footer><el-button :disabled="saving" @click="dialog = false">取消</el-button><el-button :type="kind === 'REVERSAL' ? 'danger' : 'primary'" :loading="saving" :disabled="!reason.trim()" @click="submit">确认纠错</el-button></template>
    </el-dialog>
  </main>
</template>
<style scoped>
.page { max-width: 1280px; margin: auto; padding: 32px 24px; }
.header { display: flex; justify-content: space-between; align-items: center; gap: 16px; }
.header small { color: #3475ce; } h1 { margin: 8px 0 20px; }
.panel { margin-top: 16px; border-radius: 10px; }
.filters { display: flex; flex-wrap: wrap; gap: 12px; margin-bottom: 20px; }
.total { display: flex; align-items: baseline; gap: 12px; background: #f5f7fa; border-radius: 8px; padding: 20px; }
.total strong { font-size: 36px; color: #3475ce; }
.hint { color: #64748b; font-size: 13px; }
.positive { color: #22863a; font-weight: 600; } .negative { color: #b42318; font-weight: 600; }
.pagination { margin-top: 20px; justify-content: flex-end; }
</style>
