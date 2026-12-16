<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { homeForRole } from '@/router/roleRoutes'
import { listClubs, getClub, getSchoolYear, listMyClubs, listMyReviews, listReviews,
  registerClub, updateClub, submitAnnual, decideReview } from '@/api/clubs'

const auth = useAuthStore()
const router = useRouter()
const role = computed(() => auth.actor?.role)
const active = ref('public')
const year = ref('')
const keyword = ref('')
const state = ref('PENDING')
const loading = ref(false)
const saving = ref(false)
const rows = ref([])
const page = ref(1)
const total = ref(0)
const pageSize = 10
const dialog = ref(false)
const mode = ref('')
const current = ref(null)
const form = reactive({ name: '', category: '', intro: '', contact: '', materials: '', decision: 'APPROVED', opinion: '' })
const statusLabels = { ACTIVE: '已注册', PENDING: '待审核', REJECTED: '已驳回', APPROVED: '已通过' }
const statusLabel = (value) => statusLabels[value] || value
const title = computed(() => ({ register: '社团注册申请', edit: '维护社团资料', annual: '提交年审材料', decision: '审核申请', detail: '社团详情', review: '审核记录' })[mode.value])
let loadSequence = 0

async function handleError(error) {
  if (error.response?.status === 401) {
    auth.clear()
    await router.replace('/login')
  } else ElMessage.error(error.message || '操作失败，请重试')
}
async function load(reset = false) {
  if (reset) page.value = 1
  const token = ++loadSequence
  loading.value = true
  rows.value = []
  if (reset) total.value = 0
  try {
    const params = { page: page.value, pageSize }
    let result
    if (active.value === 'public') result = await listClubs({ ...params, keyword: keyword.value.trim() })
    else if (active.value === 'mine') result = await listMyClubs(params)
    else if (active.value === 'history') result = await listMyReviews(params)
    else result = await listReviews({ ...params, status: state.value })
    if (token === loadSequence) { rows.value = result.items; total.value = result.total }
  } catch (error) { if (token === loadSequence) await handleError(error) }
  finally { if (token === loadSequence) loading.value = false }
}
async function loadYear() {
  try { year.value = await getSchoolYear() } catch (error) { await handleError(error) }
}
onMounted(async () => { await loadYear(); await load() })
function open(kind, row = null) {
  mode.value = kind; current.value = row
  Object.assign(form, { name: row?.name || '', category: row?.category || '', intro: row?.intro || '', contact: row?.contact || '', materials: '', decision: 'APPROVED', opinion: '' })
  dialog.value = true
}
async function detail(row) {
  try { open('detail', await getClub(row.id)) } catch (error) { await handleError(error) }
}
async function save() {
  if (saving.value) return
  if (mode.value === 'register' && (!form.name.trim() || !form.category.trim() || !form.intro.trim())) return ElMessage.warning('请填写名称、类别和简介')
  if (mode.value === 'edit' && !form.intro.trim()) return ElMessage.warning('请填写简介')
  if (mode.value === 'annual' && (!year.value || !form.materials.trim())) return ElMessage.warning('请填写年审材料')
  if (mode.value === 'decision' && form.decision === 'REJECTED' && !form.opinion.trim()) return ElMessage.warning('驳回必须填写原因')
  saving.value = true
  try {
    if (mode.value === 'register') await registerClub({ name: form.name, category: form.category, intro: form.intro, contact: form.contact })
    else if (mode.value === 'edit') await updateClub(current.value.id, { intro: form.intro, contact: form.contact })
    else if (mode.value === 'annual') await submitAnnual(current.value.id, { schoolYear: year.value, materials: form.materials })
    else if (mode.value === 'decision') await decideReview(current.value, { decision: form.decision, opinion: form.opinion })
    ElMessage.success('操作成功')
    dialog.value = false
    await load()
  } catch (error) { await handleError(error) }
  finally { saving.value = false }
}
</script>

<template>
  <main class="page">
    <header class="top">
      <div><small>P-05 · MOD-02</small><h1>社团管理</h1><p>当前学年：{{ year || '未配置' }}</p></div>
      <el-button @click="router.push(homeForRole(role))">返回工作台</el-button>
    </header>
    <el-card shadow="never">
      <el-tabs v-model="active" @tab-change="load(true)">
        <el-tab-pane name="public" label="有效社团展示" />
        <el-tab-pane v-if="role === 'LEADER'" name="mine" label="我的社团" />
        <el-tab-pane v-if="role === 'LEADER'" name="history" label="我的申请记录" />
        <el-tab-pane v-if="role === 'ADMIN'" name="admin" label="注册与年审审批" />
      </el-tabs>
      <div class="toolbar">
        <template v-if="active === 'public'">
          <el-input v-model="keyword" clearable placeholder="搜索社团名称" maxlength="100" @keyup.enter="load(true)" @clear="load(true)" />
          <el-button type="primary" @click="load(true)">搜索</el-button>
        </template>
        <el-button v-if="active === 'mine'" type="primary" @click="open('register')">申请注册</el-button>
        <el-select v-if="active === 'admin'" v-model="state" @change="load(true)">
          <el-option label="待审核" value="PENDING"/><el-option label="已通过" value="APPROVED"/>
          <el-option label="已驳回" value="REJECTED"/><el-option label="全部" value="ALL"/>
        </el-select>
        <el-button @click="load()">刷新</el-button>
      </div>
      <el-table v-if="active === 'public' || active === 'mine'" v-loading="loading" :data="rows" row-key="id" empty-text="暂无符合条件的社团">
        <el-table-column prop="name" label="社团名称" min-width="160"/>
        <el-table-column prop="category" label="类别" width="100"/>
        <el-table-column prop="intro" label="简介" min-width="200" show-overflow-tooltip/>
        <el-table-column prop="contact" label="联系方式" min-width="130"/>
        <el-table-column prop="validYear" label="有效学年" width="125"/>
        <el-table-column v-if="active === 'mine'" label="状态" min-width="150"><template #default="{row}">
          <el-tag :type="row.eligible ? 'success' : 'info'">{{ row.status === 'ACTIVE' && !row.eligible ? '已过有效学年' : statusLabel(row.status) }}</el-tag>
        </template></el-table-column>
        <el-table-column label="操作" min-width="190"><template #default="{row}">
          <el-button v-if="active === 'public'" link type="primary" @click="detail(row)">详情</el-button>
          <template v-else>
            <el-button v-if="row.status === 'ACTIVE'" link type="primary" @click="open('edit', row)">维护资料</el-button>
            <el-button v-if="row.status === 'ACTIVE' && !row.eligible" link type="primary" @click="open('annual', row)">提交年审</el-button>
            <el-button v-if="row.status === 'REJECTED'" link type="primary" @click="open('register', row)">重新申请</el-button>
            <span v-if="row.status === 'PENDING'">等待审批</span>
          </template>
        </template></el-table-column>
      </el-table>
      <el-table v-else v-loading="loading" :data="rows" row-key="id" empty-text="暂无审核记录">
        <el-table-column prop="clubName" label="社团" min-width="150"/>
        <el-table-column label="类型" width="90"><template #default="{row}">{{ row.kind === 'REGISTER' ? '注册' : '年审' }}</template></el-table-column>
        <el-table-column prop="schoolYear" label="学年" width="120"/>
        <el-table-column label="状态" width="100"><template #default="{row}"><el-tag>{{ statusLabel(row.status) }}</el-tag></template></el-table-column>
        <el-table-column prop="submittedAt" label="提交时间" min-width="165"/>
        <el-table-column prop="opinion" label="审核意见" min-width="150" show-overflow-tooltip/>
        <el-table-column label="操作" width="145"><template #default="{row}">
          <el-button link type="primary" @click="open('review', row)">查看</el-button>
          <el-button v-if="role === 'ADMIN' && row.status === 'PENDING'" link type="primary" @click="open('decision', row)">审核</el-button>
        </template></el-table-column>
      </el-table>
      <el-pagination class="pagination" v-model:current-page="page" :page-size="pageSize" :total="total" layout="total, prev, pager, next" @current-change="load()" />
    </el-card>
    <el-dialog v-model="dialog" :title="title" width="min(640px, 94vw)" :close-on-click-modal="!saving" :close-on-press-escape="!saving" :show-close="!saving">
      <el-descriptions v-if="mode === 'detail' && current" :column="1" border>
        <el-descriptions-item label="名称">{{ current.name }}</el-descriptions-item><el-descriptions-item label="类别">{{ current.category }}</el-descriptions-item>
        <el-descriptions-item label="简介"><div class="pre">{{ current.intro }}</div></el-descriptions-item><el-descriptions-item label="联系方式">{{ current.contact || '暂无' }}</el-descriptions-item>
        <el-descriptions-item label="有效学年">{{ current.validYear }}</el-descriptions-item>
      </el-descriptions>
      <div v-if="['review','decision'].includes(mode) && current" class="review">
        <p><strong>{{ current.clubName }}</strong> · {{ current.kind === 'REGISTER' ? '注册' : '年审' }} · {{ current.schoolYear }}</p>
        <div class="pre materials">{{ current.materials }}</div>
        <p>状态：{{ statusLabel(current.status) }}；意见：{{ current.opinion || '暂无' }}</p>
        <p v-if="current.reviewedAt">审核时间：{{ current.reviewedAt }}</p>
      </div>
      <el-form v-if="['register','edit','annual','decision'].includes(mode)" :model="form" label-width="96px">
        <template v-if="mode === 'register'">
          <el-form-item label="社团名称" required><el-input v-model="form.name" maxlength="100" :disabled="!!current"/></el-form-item>
          <el-form-item label="类别" required><el-input v-model="form.category" maxlength="32"/></el-form-item>
        </template>
        <template v-if="['register','edit'].includes(mode)">
          <el-form-item label="简介" required><el-input v-model="form.intro" type="textarea" :rows="5" maxlength="10000" show-word-limit/></el-form-item>
          <el-form-item label="联系方式"><el-input v-model="form.contact" maxlength="128"/></el-form-item>
        </template>
        <template v-if="mode === 'annual'">
          <el-form-item label="学年"><el-input :model-value="year" disabled/></el-form-item>
          <el-form-item label="年审材料" required><el-input v-model="form.materials" type="textarea" :rows="6" maxlength="10000" show-word-limit/></el-form-item>
        </template>
        <template v-if="mode === 'decision'">
          <el-form-item label="审核决定"><el-radio-group v-model="form.decision"><el-radio value="APPROVED">通过</el-radio><el-radio value="REJECTED">驳回</el-radio></el-radio-group></el-form-item>
          <el-form-item label="审核意见" :required="form.decision === 'REJECTED'"><el-input v-model="form.opinion" type="textarea" maxlength="512" :rows="4" show-word-limit/></el-form-item>
        </template>
      </el-form>
      <template #footer><el-button :disabled="saving" @click="dialog = false">关闭</el-button><el-button v-if="['register','edit','annual','decision'].includes(mode)" type="primary" :loading="saving" @click="save">确认提交</el-button></template>
    </el-dialog>
  </main>
</template>
<style scoped>
.page { max-width: 1280px; margin: auto; padding: 32px 24px; }
.top { display: flex; justify-content: space-between; align-items: center; gap: 16px; margin-bottom: 24px; }
small { color: #3475ce; font-weight: 600; }
h1 { margin: 8px 0; font-size: 30px; }
p { color: #68778b; }
.toolbar { display: flex; flex-wrap: wrap; gap: 12px; margin: 12px 0 20px; }
.toolbar .el-input { max-width: 320px; }
.toolbar .el-select { width: 160px; }
.pagination { justify-content: flex-end; margin-top: 20px; }
.pre { white-space: pre-wrap; overflow-wrap: anywhere; }
.materials { background: #f3f6fa; padding: 14px; border-radius: 6px; max-height: 260px; overflow: auto; }
</style>
