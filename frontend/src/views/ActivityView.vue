<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { homeForRole } from '@/router/roleRoutes'
import { browseActivities, myActivities, adminActivities, getActivity, editDraft, submitActivity, decideActivity, cancelActivity, getCheckCode, getShareLink } from '@/api/activities'
const route=useRoute(), router=useRouter(), auth=useAuthStore()
const mode=computed(()=>route.meta.activityMode||'public')
const detailId=computed(()=>route.params.id)
const rows=ref([]), detail=ref(null), page=ref(1), total=ref(0), loading=ref(false), busy=ref(false)
const filters=reactive({type:'',date:'',clubId:null,status:'PENDING'})
const selected=ref(null), dialog=ref(false), decisionOpen=ref(false), decision=reactive({decision:'APPROVED',opinion:''})
const form=reactive({}), code=ref(''), codeOpen=ref(false), share=ref(''), shareOpen=ref(false)
const timeFields=[['regStart','报名开始'],['regEnd','报名截止'],['startAt','活动开始'],['endAt','活动结束'],['checkStart','签到开始'],['checkEnd','签到截止']]
const labels={DRAFT:'草稿',PENDING:'待审',REJECTED:'已驳回',PUBLISHED:'已发布',ENDED:'已结项',CANCELLED:'已取消',BEFORE_REGISTRATION:'未开始报名',REGISTRATION_OPEN:'报名中',WAITING_START:'等待活动开始',IN_PROGRESS:'活动进行中',WAITING_CLOSE:'待结项',CONFIRMED:'已确认',RELEASED:'已释放'}
const name=s=>labels[s]||s||'无'
const dateText=s=>s?.replace('T',' ')||'—'
const isEditable=r=>['DRAFT','REJECTED'].includes(r.status)
const title=computed(()=>detailId.value?'活动详情':mode.value==='mine'?'活动管理':mode.value==='admin'?'活动审批':'活动浏览')
async function fail(e){if(e.response?.status===401){auth.clear();await router.replace('/login')}else ElMessage.error(e.message||'操作失败')}
let requestSeq=0
async function load(){const seq=++requestSeq;loading.value=true;detail.value=null;try{
  if(detailId.value){const d=await getActivity(detailId.value);if(seq===requestSeq)detail.value=d;return}
  const params={page:page.value,size:20};let data
  if(mode.value==='mine')data=await myActivities(params)
  else if(mode.value==='admin')data=await adminActivities({...params,status:filters.status||undefined})
  else data=await browseActivities({...params,type:filters.type||undefined,date:filters.date||undefined,clubId:filters.clubId||undefined})
  if(seq===requestSeq){rows.value=data.items;total.value=data.total}
}catch(e){if(seq===requestSeq){rows.value=[];total.value=0;await fail(e)}}finally{if(seq===requestSeq)loading.value=false}}
watch(()=>route.fullPath,()=>{page.value=1;rows.value=[];dialog.value=false;decisionOpen.value=false;codeOpen.value=false;code.value='';shareOpen.value=false;share.value='';load()},{immediate:true})
function search(){page.value=1;load()}
function open(row){selected.value=row;Object.assign(form,{title:row.title,type:row.type,description:row.description,capacity:row.capacity,points:row.points,bookingId:row.bookingStatus==='PENDING'?row.bookingId:null});for(const [field] of timeFields)form[field]=row[field];dialog.value=true}
async function save(submit){if(busy.value||!selected.value)return;busy.value=true;try{
  const result=await (submit?submitActivity:editDraft)(selected.value.id,{...form});dialog.value=false;ElMessage.success(submit?'活动已提交待审':result.bookingStatus==='RELEASED'?'草稿已保存，请重新预约场地':'草稿已保存');await load()
}catch(e){await fail(e)}finally{busy.value=false}}
function openDecision(row){selected.value=row;Object.assign(decision,{decision:'APPROVED',opinion:''});decisionOpen.value=true}
async function approve(){if(busy.value||!selected.value)return;busy.value=true;try{await decideActivity(selected.value.id,{...decision});decisionOpen.value=false;ElMessage.success('审批已完成');await load()}catch(e){await fail(e)}finally{busy.value=false}}
async function cancel(row){try{await ElMessageBox.confirm('取消后将释放场地并通知有效报名者，且不能恢复。','确认取消',{type:'warning'})}catch{return}if(busy.value)return;busy.value=true;try{await cancelActivity(row.id);ElMessage.success('活动已取消');await load()}catch(e){await fail(e)}finally{busy.value=false}}
async function showCode(row){code.value='';try{code.value=(await getCheckCode(row.id)).code;codeOpen.value=true}catch(e){await fail(e)}}
async function showShare(row){try{const result=await getShareLink(row.id);share.value=new URL(result.link,window.location.origin).href;shareOpen.value=true}catch(e){await fail(e)}}
async function copyShare(){try{await navigator.clipboard.writeText(share.value);ElMessage.success('链接已复制')}catch{ElMessage.info('请手动复制链接')}}
</script>
<template>
  <main class="page" v-loading="loading">
    <header><div><small>{{ detailId?'P-03':mode==='mine'?'P-06':mode==='admin'?'P-07':'P-02' }} · MOD-03</small><h1>{{title}}</h1><p>活动发布与场地确认同步完成，所有操作由服务端校验权限。</p></div><div class="toolbar"><el-button @click="router.push('/activity-list')">公开活动</el-button><el-button @click="router.push('/messages')">消息中心</el-button><el-button @click="router.push(homeForRole(auth.actor?.role))">返回工作台</el-button></div></header>
    <el-card v-if="detailId" shadow="never">
      <template v-if="detail"><h2>{{detail.title}}</h2><el-tag>{{name(detail.phase)}}</el-tag><el-descriptions :column="1" border class="description"><el-descriptions-item label="主办社团">{{detail.clubName}}</el-descriptions-item><el-descriptions-item label="活动类型">{{detail.type}}</el-descriptions-item><el-descriptions-item label="场地">{{detail.venueName}}</el-descriptions-item><el-descriptions-item label="报名时段">{{dateText(detail.regStart)}} 至 {{dateText(detail.regEnd)}}</el-descriptions-item><el-descriptions-item label="活动时段">{{dateText(detail.startAt)}} 至 {{dateText(detail.endAt)}}</el-descriptions-item><el-descriptions-item label="签到时段">{{dateText(detail.checkStart)}} 至 {{dateText(detail.checkEnd)}}</el-descriptions-item><el-descriptions-item label="剩余名额">{{detail.remaining}} / {{detail.capacity}}</el-descriptions-item><el-descriptions-item label="积分">{{detail.points}}</el-descriptions-item><el-descriptions-item label="活动说明"><div class="prewrap">{{detail.description}}</div></el-descriptions-item></el-descriptions><el-button v-if="detail.status==='PUBLISHED'" type="primary" @click="showShare(detail)">分享活动链接</el-button><p>报名、签到与结项将在 S7 开放。</p></template><el-empty v-else-if="!loading" description="活动不存在或不可见"/>
    </el-card>
    <el-card v-else shadow="never">
      <div class="toolbar" v-if="mode==='public'"><el-input v-model="filters.type" placeholder="活动类型（精确匹配）" clearable style="width:220px"/><el-date-picker v-model="filters.date" type="date" value-format="YYYY-MM-DD" placeholder="活动日期"/><el-input-number v-model="filters.clubId" :min="1" :controls="false" placeholder="社团编号"/><el-button type="primary" @click="search">筛选</el-button><el-button @click="Object.assign(filters,{type:'',date:'',clubId:null});search()">清空</el-button></div>
      <div class="toolbar" v-else-if="mode==='mine'"><el-button type="primary" @click="router.push('/venues')">新建活动草稿 / 场地预约</el-button><el-button @click="load">刷新</el-button></div>
      <div class="toolbar" v-else><el-select v-model="filters.status" style="width:180px" @change="search"><el-option label="全部" value=""/><el-option v-for="s in ['PENDING','PUBLISHED','REJECTED','ENDED','CANCELLED']" :key="s" :label="name(s)" :value="s"/></el-select><el-button @click="load">刷新</el-button></div>
      <el-table :data="rows" stripe><el-table-column prop="title" label="活动标题" min-width="160"/><el-table-column prop="clubName" label="社团" min-width="125"/><el-table-column prop="type" label="类别" width="90"/><el-table-column prop="venueName" label="场地" min-width="130"/><el-table-column label="开始时间" min-width="160"><template #default="{row}">{{dateText(row.startAt)}}</template></el-table-column><el-table-column label="状态" min-width="110"><template #default="{row}"><el-tag>{{name(row.status)}}</el-tag><div v-if="row.phase!==row.status">{{name(row.phase)}}</div></template></el-table-column><el-table-column label="名额" width="95"><template #default="{row}">{{row.remaining}} / {{row.capacity}}</template></el-table-column><el-table-column v-if="mode!=='public'" label="预约" min-width="100"><template #default="{row}">{{name(row.bookingStatus)}}</template></el-table-column><el-table-column label="操作" min-width="205"><template #default="{row}"><el-button v-if="['PUBLISHED','ENDED'].includes(row.status)" link type="primary" @click="router.push('/activity/'+row.id)">详情</el-button><template v-if="mode==='mine'"><el-button v-if="isEditable(row)" link type="primary" @click="open(row)">编辑 / 提交</el-button><el-button v-if="isEditable(row)" link @click="router.push('/venues')">重新预约</el-button><el-button v-if="row.status==='PUBLISHED'" link type="primary" @click="showCode(row)">签到码</el-button><el-button v-if="row.status==='PUBLISHED'&&['BEFORE_REGISTRATION','REGISTRATION_OPEN','WAITING_START'].includes(row.phase)" link type="danger" @click="cancel(row)">取消</el-button></template><el-button v-if="mode==='admin'&&row.status==='PENDING'" link type="primary" @click="openDecision(row)">审核</el-button><el-button v-if="mode!=='public'&&row.reviewOpinion" link @click="ElMessage.info(row.reviewOpinion)">审核意见</el-button></template></el-table-column></el-table>
      <el-pagination v-model:current-page="page" :page-size="20" :total="total" layout="total, prev, pager, next" @current-change="load"/>
    </el-card>
    <el-dialog v-model="dialog" title="编辑活动 / 提交审批" width="min(780px, 94vw)"><el-alert type="info" :closable="false" title="修改活动起止时间后须先保存草稿，再重新预约。提交审批须有待确认预约。"/><el-form label-position="top" class="form-grid"><el-form-item label="标题"><el-input v-model="form.title" maxlength="128"/></el-form-item><el-form-item label="类型"><el-input v-model="form.type" maxlength="32"/></el-form-item><el-form-item v-for="[field,label] in timeFields" :key="field" :label="label"><el-date-picker v-model="form[field]" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss"/></el-form-item><el-form-item label="名额"><el-input-number v-model="form.capacity" :min="1"/></el-form-item><el-form-item label="积分"><el-input-number v-model="form.points" :min="0" :max="10"/></el-form-item><el-form-item label="关联预约"><span>{{form.bookingId||'无待确认预约'}}</span></el-form-item><el-form-item label="活动说明"><el-input v-model="form.description" type="textarea" maxlength="10000"/></el-form-item></el-form><template #footer><el-button @click="dialog=false">返回</el-button><el-button :loading="busy" @click="save(false)">保存草稿</el-button><el-button type="primary" :disabled="!form.bookingId" :loading="busy" @click="save(true)">提交审批</el-button></template></el-dialog>
    <el-dialog v-model="decisionOpen" title="活动审批" width="min(620px,94vw)"><template v-if="selected"><el-descriptions :column="1" border><el-descriptions-item label="活动">{{selected.title}}</el-descriptions-item><el-descriptions-item label="社团及场地">{{selected.clubName}} / {{selected.venueName}}</el-descriptions-item><el-descriptions-item label="活动时间">{{dateText(selected.startAt)}} 至 {{dateText(selected.endAt)}}</el-descriptions-item><el-descriptions-item label="报名时间">{{dateText(selected.regStart)}} 至 {{dateText(selected.regEnd)}}</el-descriptions-item><el-descriptions-item label="签到时间">{{dateText(selected.checkStart)}} 至 {{dateText(selected.checkEnd)}}</el-descriptions-item><el-descriptions-item label="名额及积分">{{selected.capacity}} 人 / {{selected.points}} 分</el-descriptions-item><el-descriptions-item label="活动说明">{{selected.description}}</el-descriptions-item></el-descriptions></template><el-form label-position="top" class="description"><el-form-item label="审核结果"><el-radio-group v-model="decision.decision"><el-radio value="APPROVED">通过</el-radio><el-radio value="REJECTED">驳回</el-radio></el-radio-group></el-form-item><el-form-item :label="decision.decision==='REJECTED'?'驳回原因（必填）':'审核意见'"><el-input v-model="decision.opinion" type="textarea" maxlength="512"/></el-form-item></el-form><template #footer><el-button @click="decisionOpen=false">取消</el-button><el-button type="primary" :loading="busy" @click="approve">确认审批</el-button></template></el-dialog>
    <el-dialog v-model="codeOpen" title="负责人专用签到码" width="min(420px,90vw)" @closed="code=''"><p>请仅在签到现场公布，不要提前外发。</p><h2 class="code">{{code}}</h2></el-dialog>
    <el-dialog v-model="shareOpen" title="手动分享活动" width="min(560px,90vw)" @closed="share=''"><el-input :model-value="share" readonly/><p>仅登录用户可访问；本地地址仅本机可用。</p><el-button @click="copyShare">复制链接</el-button></el-dialog>
  </main>
</template>
<style scoped>
.page{max-width:1280px;margin:auto;padding:32px 24px}header{display:flex;flex-wrap:wrap;justify-content:space-between;align-items:center;gap:12px;margin-bottom:20px}small{color:#3475ce;font-weight:600}h1{margin:8px 0}p{color:#758396}.toolbar{display:flex;flex-wrap:wrap;gap:12px;margin:12px 0}.form-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:8px 20px;margin-top:16px}.el-pagination,.description{margin:18px 0}.prewrap{white-space:pre-wrap;overflow-wrap:anywhere}.code{letter-spacing:5px;text-align:center}
</style>
