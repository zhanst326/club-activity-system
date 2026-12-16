<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { homeForRole } from '@/router/roleRoutes'
import { listMyClubs } from '@/api/clubs'
import { listVenues, createVenue, updateVenue, checkAvailability, requestBooking, listMyBookings, listDrafts } from '@/api/venues'
const auth = useAuthStore(), router = useRouter()
const admin = computed(() => auth.actor?.role === 'ADMIN')
const rows=ref([]), total=ref(0), page=ref(1), loading=ref(false), busy=ref(false)
const clubs=ref([]), drafts=ref([]), bookings=ref([])
const edit=ref(false), editId=ref(null), venueForm=reactive({name:'',capacity:30,isOpen:true})
const selected=ref(null), mode=ref('new'), draftId=ref(null)
const form=reactive({clubId:null,title:'',type:'',description:'',regStart:'',regEnd:'',startAt:'',endAt:'',checkStart:'',checkEnd:'',capacity:20,points:0})
const check=reactive({startAt:'',endAt:'',capacity:20})
const result=ref(null), tab=ref('venues')
const fmt='YYYY-MM-DDTHH:mm:ss'
const stateLabels={PENDING:'待确认',CONFIRMED:'已确认',RELEASED:'已释放',REJECTED:'已驳回',DRAFT:'草稿'}
async function fail(e){if(e.response?.status===401){auth.clear();await router.replace('/login')}else ElMessage.error(e.message||'操作失败')}
async function load(){loading.value=true;try{const data=await listVenues({page:page.value,size:20});rows.value=data.items;total.value=data.total} catch(e){await fail(e)}finally{loading.value=false}}
async function refreshLeader(){if(admin.value)return;try{const [c,d,b]=await Promise.all([listMyClubs({page:1,pageSize:100}),listDrafts(),listMyBookings()]);clubs.value=c.items.filter(x=>x.eligible);drafts.value=d;bookings.value=b}catch(e){await fail(e)}}
onMounted(async()=>{await load();await refreshLeader()})
function openEdit(row){editId.value=row?.id??null;Object.assign(venueForm,row?{name:row.name,capacity:row.capacity,isOpen:row.isOpen}:{name:'',capacity:30,isOpen:true});edit.value=true}
async function saveVenue(){if(busy.value)return;busy.value=true;try{if(editId.value)await updateVenue(editId.value,{...venueForm});else await createVenue({...venueForm});edit.value=false;ElMessage.success('场地保存成功');await load()}catch(e){await fail(e)}finally{busy.value=false}}
function choose(row){selected.value=row;result.value=null;tab.value='booking'}
function chooseDraft(id){const d=drafts.value.find(x=>x.id===id);if(d)Object.assign(check,{startAt:d.startAt,endAt:d.endAt,capacity:d.capacity})}
const bookingTimes=computed(()=>!admin.value&&mode.value==='new'?{startAt:form.startAt,endAt:form.endAt,capacity:form.capacity}:{...check})
async function inspect(){if(!selected.value||busy.value)return;busy.value=true;result.value=null;try{result.value=await checkAvailability(selected.value.id,bookingTimes.value)}catch(e){await fail(e)}finally{busy.value=false}}
async function submit(){if(!selected.value||busy.value)return;busy.value=true;try{const {startAt,endAt}=bookingTimes.value;const body={venueId:selected.value.id,startAt,endAt};if(mode.value==='new')body.draft={...form};else body.activityId=draftId.value;await requestBooking(body);ElMessage.success('待确认预约已保存；尚未占用场地');result.value=null;await refreshLeader();tab.value='history'}catch(e){await fail(e)}finally{busy.value=false}}
</script>

<template>
  <main class="page">
    <header><div><small>P-08 · MOD-05</small><h1>场地管理与预约</h1><p>预约提交后待确认，活动审批通过时才正式占用场地。</p></div><el-button @click="router.push(homeForRole(auth.actor.role))">返回工作台</el-button></header>
    <el-card shadow="never">
      <el-tabs v-model="tab">
        <el-tab-pane label="场地列表" name="venues">
          <div class="toolbar"><el-button v-if="admin" type="primary" @click="openEdit(null)">新增场地</el-button><el-button @click="load">刷新</el-button></div>
          <el-table v-loading="loading" :data="rows" stripe>
            <el-table-column prop="name" label="场地名称" min-width="160"/><el-table-column prop="capacity" label="容量" width="100"/>
            <el-table-column label="状态" width="100"><template #default="{row}"><el-tag :type="row.isOpen?'success':'info'">{{ row.isOpen?'开放':'关闭' }}</el-tag></template></el-table-column>
            <el-table-column label="操作" min-width="170"><template #default="{row}"><el-button v-if="admin" link type="primary" @click="openEdit(row)">维护</el-button><el-button link type="primary" @click="choose(row)">{{ admin?'冲突检测':'检测 / 预约' }}</el-button></template></el-table-column>
          </el-table>
          <el-pagination v-model:current-page="page" :page-size="20" :total="total" layout="total, prev, pager, next" @current-change="load"/>
        </el-tab-pane>
        <el-tab-pane :label="admin?'冲突检测':'检测与预约'" name="booking">
          <el-empty v-if="!selected" description="请先从场地列表选择场地"/>
          <template v-else>
            <h3>{{ selected.name }} · 容量 {{ selected.capacity }}</h3>
            <el-alert title="检测结果仅供参考，正式审批时将在事务中锁定场地并再次检测。" type="info" :closable="false"/>
            <el-radio-group v-if="!admin" v-model="mode" class="toolbar" @change="result=null"><el-radio-button value="new">新活动草稿</el-radio-button><el-radio-button value="existing">已有草稿</el-radio-button></el-radio-group>
            <el-form label-position="top" class="form-grid">
              <template v-if="!admin && mode==='new'">
                <el-form-item label="有效社团"><el-select v-model="form.clubId" placeholder="选择本人的有效社团"><el-option v-for="c in clubs" :key="c.id" :label="c.name" :value="c.id"/></el-select></el-form-item>
                <el-form-item label="活动标题"><el-input v-model="form.title" maxlength="128"/></el-form-item>
                <el-form-item label="活动类型"><el-input v-model="form.type" maxlength="32"/></el-form-item>
                <el-form-item label="活动名额"><el-input-number v-model="form.capacity" :min="1"/></el-form-item>
                <el-form-item v-for="field in [['regStart','报名开始'],['regEnd','报名截止'],['startAt','活动开始'],['endAt','活动结束'],['checkStart','签到开始'],['checkEnd','签到截止']]" :key="field[0]" :label="field[1]"><el-date-picker v-model="form[field[0]]" type="datetime" :value-format="fmt"/></el-form-item>
                <el-form-item label="拟认定积分"><el-input-number v-model="form.points" :min="0" :max="10"/></el-form-item>
                <el-form-item label="活动说明"><el-input v-model="form.description" type="textarea" maxlength="10000"/></el-form-item>
              </template>
              <template v-else>
                <el-form-item v-if="!admin" label="已有草稿"><el-select v-model="draftId" @change="chooseDraft"><el-option v-for="d in drafts" :key="d.id" :label="`${d.title} (#${d.id})`" :value="d.id"/></el-select></el-form-item>
                <el-form-item label="开始时间"><el-date-picker v-model="check.startAt" type="datetime" :value-format="fmt" :disabled="!admin"/></el-form-item>
                <el-form-item label="结束时间"><el-date-picker v-model="check.endAt" type="datetime" :value-format="fmt" :disabled="!admin"/></el-form-item>
                <el-form-item label="名额"><el-input-number v-model="check.capacity" :min="1" :disabled="!admin"/></el-form-item>
              </template>
            </el-form>
            <el-alert v-if="result" :title="result.reason" :type="result.available?'success':'error'" :closable="false"/>
            <div class="toolbar"><el-button :loading="busy" @click="inspect">检测可用性</el-button><el-button v-if="!admin" :loading="busy" type="primary" @click="submit">提交待确认预约</el-button></div>
          </template>
        </el-tab-pane>
        <el-tab-pane v-if="!admin" label="我的预约" name="history">
          <el-button @click="refreshLeader">刷新记录</el-button><el-table :data="bookings" stripe><el-table-column prop="bookingId" label="预约编号"/><el-table-column prop="activityId" label="活动编号"/><el-table-column prop="venueId" label="场地编号"/><el-table-column prop="startAt" label="开始时间" min-width="160"/><el-table-column prop="endAt" label="结束时间" min-width="160"/><el-table-column label="状态"><template #default="{row}">{{ stateLabels[row.status]||row.status }}</template></el-table-column></el-table>
          <p>仅显示最近100条本人社团的预约。提交预约后前往活动管理页面提交审批。</p><el-button type="primary" @click="router.push('/manage-activities')">前往活动管理</el-button>
        </el-tab-pane>
      </el-tabs>
    </el-card>
    <el-dialog v-model="edit" :title="editId?'维护场地':'新增场地'" width="min(480px, 92vw)"><el-form label-position="top"><el-form-item label="名称"><el-input v-model="venueForm.name" maxlength="100"/></el-form-item><el-form-item label="容量"><el-input-number v-model="venueForm.capacity" :min="1"/></el-form-item><el-form-item label="开放状态"><el-switch v-model="venueForm.isOpen"/></el-form-item></el-form><template #footer><el-button @click="edit=false">取消</el-button><el-button type="primary" :loading="busy" @click="saveVenue">保存</el-button></template></el-dialog>
  </main>
</template>
<style scoped>
.page{max-width:1180px;margin:auto;padding:32px 24px}header{display:flex;justify-content:space-between;align-items:center;gap:12px;margin-bottom:24px}small{color:#3475ce;font-weight:600}h1{margin:8px 0}p{color:#758396}.toolbar{display:flex;gap:12px;margin:16px 0}.form-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:8px 24px;margin-top:18px}.el-pagination{margin-top:16px}.el-select{width:100%}
</style>
