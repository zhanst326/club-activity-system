<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { homeForRole } from '@/router/roleRoutes'
import { getActivity, myActivities } from '@/api/activities'
import * as api from '@/api/participation'
const route=useRoute(),router=useRouter(),auth=useAuthStore()
const mode=computed(()=>route.meta.participationMode),id=computed(()=>Number(route.params.id))
const rows=ref([]),total=ref(0),page=ref(1),info=ref(null),activity=ref(null),loading=ref(false),busy=ref(false),code=ref(''),next=ref(1),filter=ref('PENDING')
const title=computed(()=>({student:'活动报名与签到',mine:'我的报名记录',leader:'报名名单、名额与结项',quota:'名额调整申请',admin:'名额调整审批'})[mode.value])
let seq=0
async function fail(e){if(e.response?.status===401){auth.clear();await router.replace('/login')}else ElMessage.error(e.message||'操作失败')}
async function load(){const key=++seq;loading.value=true;try{const m=mode.value,p={page:page.value,size:20};let data=null,a=null,s=null
 if(m==='student'){a=await getActivity(id.value);s=await api.state(id.value)}
 else if(m==='mine')data=await api.mine(p)
 else if(m==='leader'){s=await api.summary(id.value);data=await api.members(id.value,p)}
 else data=await api.quotas(m==='admin',{...p,status:filter.value||undefined})
 if(key!==seq)return;activity.value=a;info.value=s;rows.value=data?.items||[];total.value=data?.total||0
}catch(e){if(key===seq){rows.value=[];total.value=0;info.value=null;activity.value=null;await fail(e)}}finally{if(key===seq)loading.value=false}}
watch(()=>route.fullPath,()=>{page.value=1;code.value='';filter.value='PENDING';load()},{immediate:true})
async function run(fn,message){if(busy.value)return;busy.value=true;try{await fn();ElMessage.success(message);await load()}catch(e){await fail(e)}finally{busy.value=false}}
async function cancelRow(row){try{await ElMessageBox.confirm('确认取消报名？截止后不可取消。','取消报名')}catch{return}await run(()=>api.cancelRegistration(row.id),'已取消报名')}
async function finish(){try{await ElMessageBox.confirm('结项后锁定参与记录并自动认定积分，不能撤销。','确认结项',{type:'warning'})}catch{return}await run(()=>api.closeActivity(id.value),'结项及积分认定成功')}
async function decide(row,decision){let opinion='';if(decision==='REJECTED'){try{const r=await ElMessageBox.prompt('请输入驳回原因','驳回申请',{inputValidator:v=>!!v?.trim()&&v.length<=512||'请输入1至512字符'});opinion=r.value}catch{return}}else{try{await ElMessageBox.confirm(`确认将名额从 ${row.oldCapacity} 调整为 ${row.newCapacity}？`,'批准名额调整')}catch{return}}await run(()=>api.decideQuota(row.id,decision,opinion),'审批完成')}
const dateText=v=>v?.replace('T',' ')||'—'
</script>
<template>
 <main class="page" v-loading="loading">
 <header><div><small>MOD-04 · P-03 / P-04 / P-06 / P-07</small><h1>{{title}}</h1></div><div><el-button @click="load">刷新</el-button><el-button @click="router.push(homeForRole(auth.actor?.role))">返回工作台</el-button></div></header>
 <el-card v-if="mode==='student' && info && activity" shadow="never">
 <h2>{{activity.title}}</h2><p>报名：{{dateText(activity.regStart)}} 至 {{dateText(activity.regEnd)}}</p><p>签到：{{dateText(activity.checkStart)}} 至 {{dateText(activity.checkEnd)}}</p><p>剩余名额：{{info.remaining}} / {{activity.capacity}}</p><p>个人状态：{{info.checked?'已签到':info.registered?'已报名':'未报名'}}</p>
 <el-button type="primary" :loading="busy" :disabled="info.registered||activity.phase!=='REGISTRATION_OPEN'||info.remaining===0" @click="run(()=>api.register(id),'报名成功')">报名</el-button>
 <el-button :disabled="!info.registered||activity.phase!=='REGISTRATION_OPEN'" @click="cancelRow({id:info.registrationId})">取消报名</el-button>
 <el-divider>现场签到</el-divider><div class="toolbar"><el-input v-model="code" maxlength="8" placeholder="8位签到码" style="width:220px"/><el-button type="primary" :loading="busy" :disabled="!info.registered||info.checked||activity.status!=='PUBLISHED'||!/^\d{8}$/.test(code)" @click="run(async()=>{try{await api.checkin(id,code)}finally{code=''}},'签到成功')">签到</el-button></div><p>签到窗口以服务器时间为准。</p>
 <el-button link @click="router.push('/activity/'+id)">返回活动详情</el-button></el-card>
 <el-card v-else-if="mode==='mine'" shadow="never"><el-table :data="rows"><el-table-column prop="title" label="活动"/><el-table-column prop="status" label="报名状态"/><el-table-column label="签到"><template #default="{row}">{{row.checked?'已签到':'未签到'}}</template></el-table-column><el-table-column label="操作"><template #default="{row}"><el-button v-if="['PUBLISHED','ENDED'].includes(row.activityStatus)" link type="primary" @click="router.push('/participation/'+row.activityId)">查看</el-button><el-button v-if="row.status==='ACTIVE'&&row.activityStatus==='PUBLISHED'" link @click="cancelRow(row)">取消报名</el-button></template></el-table-column></el-table></el-card>
 <el-card v-else-if="mode==='leader'&&info" shadow="never"><el-descriptions border :column="2"><el-descriptions-item label="有效报名">{{info.registered}}</el-descriptions-item><el-descriptions-item label="有效签到">{{info.checked}}</el-descriptions-item><el-descriptions-item label="活动状态">{{info.status}}</el-descriptions-item><el-descriptions-item label="批准积分">{{info.points}}</el-descriptions-item></el-descriptions><div class="toolbar"><el-button @click="run(()=>api.exportMembers(id),'名单已导出')">导出 CSV</el-button><el-button type="primary" :disabled="info.status!=='PUBLISHED'" :loading="busy" @click="finish">确认结项</el-button><el-button @click="router.push('/my-quotas')">名额申请记录</el-button></div><div class="toolbar"><el-input-number v-model="next" :min="1"/><el-button :disabled="info.status!=='PUBLISHED'" :loading="busy" @click="run(()=>api.requestQuota(id,next),'申请已提交')">申请新名额</el-button></div><el-table :data="rows"><el-table-column prop="studentNo" label="学号"/><el-table-column prop="name" label="姓名"/><el-table-column label="报名时间"><template #default="{row}">{{dateText(row.registeredAt)}}</template></el-table-column><el-table-column label="签到时间"><template #default="{row}">{{dateText(row.checkedAt)}}</template></el-table-column></el-table></el-card>
 <el-card v-else-if="['quota','admin'].includes(mode)" shadow="never"><el-select v-model="filter" @change="page=1;load()" style="width:180px"><el-option label="全部" value=""/><el-option v-for="s in ['PENDING','APPROVED','REJECTED']" :key="s" :label="s" :value="s"/></el-select><el-table :data="rows"><el-table-column prop="title" label="活动"/><el-table-column prop="oldCapacity" label="原名额"/><el-table-column prop="newCapacity" label="申请名额"/><el-table-column prop="status" label="状态"/><el-table-column prop="opinion" label="意见"/><el-table-column v-if="mode==='admin'" label="审批"><template #default="{row}"><el-button v-if="row.status==='PENDING'" link type="primary" :disabled="busy" @click="decide(row,'APPROVED')">通过</el-button><el-button v-if="row.status==='PENDING'" link type="danger" :disabled="busy" @click="decide(row,'REJECTED')">驳回</el-button></template></el-table-column></el-table></el-card>
 <el-pagination v-if="mode!=='student'" v-model:current-page="page" :page-size="20" :total="total" layout="total, prev, pager, next" @current-change="load"/>
 </main>
</template>
<style scoped>
.page{max-width:1180px;margin:auto;padding:32px 24px}header,.toolbar{display:flex;flex-wrap:wrap;justify-content:space-between;align-items:center;gap:12px;margin:12px 0}small{color:#3475ce}h1{margin:8px 0}p{color:#687589}.el-pagination{margin:20px 0}
</style>
