<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { homeForRole } from '@/router/roleRoutes'
import * as api from '@/api/reviews'

const auth = useAuthStore(), router = useRouter()
const student = computed(() => auth.actor?.role === 'STUDENT')
const admin = computed(() => auth.actor?.role === 'ADMIN')
const activities = ref([]), total = ref(0), page = ref(1), selected = ref(null)
const feedback = ref(null), own = ref(null), commentPage = ref(1), size = 20
const rating = ref(0), comment = ref(''), loading = ref(false), detailLoading = ref(false), saving = ref(false), error = ref('')
let detailSequence = 0
async function load() {
  loading.value = true; error.value = ''
  try { const data = await api.activities({ page: page.value, size }); activities.value = data.items; total.value = data.total }
  catch (e) { error.value = e.message || '活动查询失败'; activities.value = []; total.value = 0 }
  finally { loading.value = false }
}
async function detail(row, reset = true) {
  if (reset) { selected.value = row; commentPage.value = 1; rating.value = 0; comment.value = '' }
  const sequence = ++detailSequence; detailLoading.value = true; error.value = ''; own.value = null; feedback.value = null
  try {
    if (student.value) { const data = await api.own(row.id); if (sequence === detailSequence) own.value = data }
    else { const data = await api.feedback(row.id, { page: commentPage.value, size }); if (sequence === detailSequence) feedback.value = data }
  } catch (e) { if (sequence === detailSequence) error.value = e.message || '反馈查询失败' }
  finally { if (sequence === detailSequence) detailLoading.value = false }
}
async function submitReview() {
  if (saving.value || detailLoading.value || !selected.value || own.value || rating.value < 1 || rating.value > 5 || error.value) return
  const row = selected.value; saving.value = true
  try { await api.submit(row.id, { rating: rating.value, comment: comment.value.trim() || null }); ElMessage.success('评价提交成功'); await load(); await detail(row) }
  catch (e) { ElMessage.error(e.message || '提交失败') }
  finally { saving.value = false }
}
async function hideReview(row) {
  if (saving.value || !row.visible) return
  const activity = selected.value; saving.value = true
  try {
    await ElMessageBox.confirm('隐藏后负责人不再看到该评论，评分仍然计入统计。确认隐藏？', '评论管理', { type: 'warning' })
    await api.hide(row.reviewId); ElMessage.success('评论已隐藏'); await detail(activity, false)
  } catch (e) { if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || '隐藏失败') }
  finally { saving.value = false }
}
async function changePage(p) { page.value = p; selected.value = null; ++detailSequence; detailLoading.value = false; await load() }
async function changeComments(p) { commentPage.value = p; await detail(selected.value, false) }
onMounted(load)
</script>

<template>
  <main class="page">
    <header class="header"><div><small>MOD-07 · P-09</small><h1>{{ student ? '我的活动评价' : admin ? '活动评价管理' : '社团活动反馈' }}</h1></div><el-button @click="router.push(homeForRole(auth.actor?.role))">返回工作台</el-button></header>
    <el-alert v-if="error" :title="error" type="error" :closable="false" show-icon />
    <el-card shadow="never" class="panel">
      <div class="toolbar"><strong>{{ student ? '可评价的已结项活动' : '已结项活动' }}</strong><el-button :disabled="saving" @click="load">刷新</el-button></div>
      <p class="hint">{{ student ? '评价完全自愿，不评价不影响积分。请勿在评论中填写姓名、学号、联系方式等个人信息。' : '反馈不显示评价人身份；隐藏评论不影响评分统计。' }}</p>
      <el-table v-loading="loading" :data="activities" empty-text="暂无符合条件的活动">
        <el-table-column prop="title" label="活动名称" min-width="180" />
        <el-table-column prop="clubName" label="社团" min-width="120" />
        <el-table-column v-if="student" label="评价状态" width="110"><template #default="{row}"><el-tag :type="row.reviewed ? 'success' : 'info'">{{ row.reviewed ? '已评价' : '未评价' }}</el-tag></template></el-table-column>
        <el-table-column label="操作" width="120"><template #default="{row}"><el-button link type="primary" :disabled="saving" @click="detail(row)">{{ student && !row.reviewed ? '提交评价' : '查看' }}</el-button></template></el-table-column>
      </el-table>
      <el-pagination class="pagination" :current-page="page" :page-size="size" :total="total" layout="prev, pager, next, total" :disabled="saving" @current-change="changePage" />
    </el-card>
    <el-card v-if="selected" v-loading="detailLoading" shadow="never" class="panel">
      <h2>{{ selected.title }}</h2>
      <template v-if="student && !detailLoading && !error">
        <template v-if="own"><p>已提交评分：{{ own.rating }} / 5</p><p class="comment">{{ own.comment || '未填写评论' }}</p><el-tag v-if="!own.visible" type="warning">评论已被隐藏</el-tag></template>
        <template v-else><p>活动评分（必填）</p><el-rate v-model="rating" :max="5" /><p>文字评论（选填）</p><el-input v-model="comment" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="分享活动体验，请勿填写个人信息" /><p><el-button type="primary" :loading="saving" :disabled="rating < 1" @click="submitReview">确认提交评价</el-button></p><p class="hint">每人每活动仅可提交一次，提交后不能修改。</p></template>
      </template>
      <template v-else-if="feedback && !detailLoading">
        <div class="metrics"><div><small>平均评分</small><strong>{{ feedback.avg == null ? '未评价' : Number(feedback.avg).toFixed(2) }}</strong></div><div><small>评价数量</small><strong>{{ feedback.count }}</strong></div></div>
        <el-table :data="feedback.maskedComments" empty-text="暂无可展示评论">
          <el-table-column prop="rating" label="评分" width="80" />
          <el-table-column label="脱敏评论" min-width="220"><template #default="{row}"><span class="comment">{{ row.comment }}</span></template></el-table-column>
          <el-table-column v-if="admin" label="可见性" width="110"><template #default="{row}"><el-tag :type="row.visible ? 'success' : 'info'">{{ row.visible ? '可见' : '已隐藏' }}</el-tag></template></el-table-column>
          <el-table-column v-if="admin" label="操作" width="100"><template #default="{row}"><el-button link type="danger" :disabled="!row.visible || saving" @click="hideReview(row)">隐藏</el-button></template></el-table-column>
        </el-table>
        <el-pagination class="pagination" :current-page="commentPage" :page-size="size" :total="feedback.commentTotal" layout="prev, pager, next, total" :disabled="saving" @current-change="changeComments" />
      </template>
    </el-card>
  </main>
</template>
<style scoped>
.page { max-width: 1100px; margin: auto; padding: 32px 24px; }
.header,.toolbar { display:flex; align-items:center; justify-content:space-between; gap:16px; }
.header small { color:#3475ce; } h1 { margin:8px 0 20px; } h2 { font-size:20px; }
.panel { margin-top:18px; border-radius:10px; } .hint { color:#758396; font-size:14px; }
.pagination { margin-top:16px; } .metrics { display:flex; gap:36px; margin:20px 0; }
.metrics div { display:grid; gap:8px; } .metrics small { color:#758396; } .metrics strong { font-size:26px; color:#3475ce; }
.comment { white-space:pre-wrap; overflow-wrap:anywhere; }
</style>
