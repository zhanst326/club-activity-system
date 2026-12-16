<script setup>
import { onMounted,ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { homeForRole } from '@/router/roleRoutes'
import { getMessages,readMessage } from '@/api/activities'
const router=useRouter(),auth=useAuthStore()
const rows=ref([]),total=ref(0),page=ref(1),loading=ref(false),busy=ref(null)
async function fail(e){if(e.response?.status===401){auth.clear();await router.replace('/login')}else ElMessage.error(e.message||'消息操作失败')}
async function load(){loading.value=true;try{const d=await getMessages({page:page.value,size:20});rows.value=d.items;total.value=d.total}catch(e){await fail(e)}finally{loading.value=false}}
async function read(row){if(busy.value!==null)return;busy.value=row.id;try{await readMessage(row.id);row.read=true}catch(e){await fail(e)}finally{busy.value=null}}
onMounted(load)
</script>
<template>
  <main class="page"><header><div><small>P-11 · MOD-03</small><h1>站内消息</h1><p>仅显示当前账号收到的通知。</p></div><el-button @click="router.push(homeForRole(auth.actor?.role))">返回工作台</el-button></header>
  <el-card shadow="never"><el-button @click="load">刷新消息</el-button><el-table v-loading="loading" :data="rows" stripe><el-table-column label="消息内容" min-width="260"><template #default="{row}"><div class="content">{{row.content}}</div></template></el-table-column><el-table-column prop="objectType" label="关联类型" width="100"/><el-table-column label="时间" min-width="160"><template #default="{row}">{{row.createdAt?.replace('T',' ')}}</template></el-table-column><el-table-column label="状态" width="90"><template #default="{row}"><el-tag :type="row.read?'info':'warning'">{{row.read?'已读':'未读'}}</el-tag></template></el-table-column><el-table-column label="操作" min-width="160"><template #default="{row}"><el-button v-if="!row.read" link type="primary" :loading="busy===row.id" @click="read(row)">标为已读</el-button><el-button v-if="row.link" link @click="router.push(row.link)">查看活动</el-button></template></el-table-column></el-table><el-pagination v-model:current-page="page" :page-size="20" :total="total" layout="total, prev, pager, next" @current-change="load"/></el-card></main>
</template>
<style scoped>
.page{max-width:1120px;margin:auto;padding:32px 24px}header{display:flex;flex-wrap:wrap;justify-content:space-between;align-items:center;gap:12px;margin-bottom:24px}small{color:#3475ce;font-weight:600}p{color:#758396}.el-table,.el-pagination{margin-top:16px}.content{white-space:pre-wrap;overflow-wrap:anywhere}
</style>
