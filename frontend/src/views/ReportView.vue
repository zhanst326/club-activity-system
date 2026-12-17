<script setup>
import { ref, computed, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { useAuthStore } from '@/stores/auth'
import { homeForRole } from '@/router/roleRoutes'
import * as api from '@/api/reports'
const router=useRouter(),auth=useAuthStore()
const options=ref({semesters:[],clubs:[],types:[]}), semesterId=ref(null),clubId=ref(null),type=ref(null)
const report=ref(null),applied=ref(null),loading=ref(false),exporting=ref(false),error=ref(''),dimension=ref('byClub'),page=ref(1)
const barEl=ref(null),pieEl=ref(null);let bar,pie,observer,disposed=false
const fields=[['activityCount','活动数'],['registrationCount','报名人次'],['checkinCount','签到人次'],['netPoints','净积分'],['reviewCount','评价数'],['avgRating','平均评分']]
const groups=computed(()=>report.value?.[dimension.value]||[])
const detail=computed(()=> (report.value?.items||[]).slice((page.value-1)*15,page.value*15))
const display=(v,k)=>v==null?(k==='avgRating'?'未评价':'—'):k==='avgRating'?Number(v).toFixed(2):v
function filters(){return Object.fromEntries(Object.entries({semesterId:semesterId.value,clubId:clubId.value,type:type.value}).filter(([,v])=>v!=null&&v!==''))}
const dirty=computed(()=>JSON.stringify(filters())!==JSON.stringify(applied.value))
async function draw(){await nextTick();if(disposed||!barEl.value||!pieEl.value)return
  if(!groups.value.length){bar?.clear();pie?.clear();return}
  if(!bar)bar=echarts.init(barEl.value);if(!pie)pie=echarts.init(pieEl.value)
  const data=groups.value
  bar.setOption({tooltip:{trigger:'axis',confine:true,renderMode:'richText'},legend:{},grid:{left:45,right:20,bottom:75},xAxis:{type:'category',data:data.map(g=>g.name),axisLabel:{rotate:30,interval:0,overflow:'truncate',width:100}},yAxis:{type:'value',minInterval:1},series:[{name:'报名人次',type:'bar',data:data.map(g=>g.metrics.registrationCount)},{name:'签到人次',type:'bar',data:data.map(g=>g.metrics.checkinCount)}]},true)
  bar.resize();pie.resize();
  pie.setOption({tooltip:{trigger:'item',confine:true,renderMode:'richText'},series:[{name:'活动数',type:'pie',radius:['35%','65%'],data:data.map(g=>({name:g.name,value:g.metrics.activityCount})),label:{show:true}}]},true)
}
async function load(){if(loading.value)return;loading.value=true;error.value='';const params=filters();try{report.value=await api.query(params);applied.value=params;page.value=1;await draw()}catch(e){error.value=e.message||'统计查询失败';report.value=null;applied.value=null;bar?.clear();pie?.clear()}finally{loading.value=false}}
async function download(){if(!report.value||dirty.value||exporting.value)return;exporting.value=true;try{await api.exportReport(applied.value);ElMessage.success('报表已导出')}catch(e){ElMessage.error(e.message||'导出失败，请重试')}finally{exporting.value=false}}
onMounted(async()=>{try{options.value=await api.options();if(disposed)return;await load()}catch(e){error.value=e.message||'筛选项加载失败'}if(disposed)return;observer=new ResizeObserver(()=>{bar?.resize();pie?.resize()});if(barEl.value)observer.observe(barEl.value);if(pieEl.value)observer.observe(pieEl.value)})
onBeforeUnmount(()=>{disposed=true;observer?.disconnect();bar?.dispose();pie?.dispose()})
</script>
<template>
  <main class="page">
    <header class="header"><div><small>MOD-08 · P-10</small><h1>活动统计报表</h1></div><el-button @click="router.push(homeForRole(auth.actor?.role))">返回工作台</el-button></header>
    <el-alert v-if="error" :title="error" type="error" :closable="false" show-icon />
    <el-card shadow="never"><div class="filters"><el-select v-model="semesterId" clearable placeholder="全部学期"><el-option v-for="s in options.semesters" :key="s.id" :label="s.name" :value="s.id" /></el-select><el-select v-model="clubId" clearable placeholder="授权范围内全部社团"><el-option v-for="c in options.clubs" :key="c.id" :label="c.name" :value="c.id" /></el-select><el-select v-model="type" clearable placeholder="全部活动类型"><el-option v-for="t in options.types" :key="t" :label="t" :value="t" /></el-select><el-button type="primary" :loading="loading" @click="load">查询</el-button><el-button :disabled="dirty||!report||loading" :loading="exporting" @click="download">导出 CSV</el-button></div><p class="hint">仅统计已结项活动。导出使用已查询条件，重新读取最新数据；数据变动后请刷新。评价均值包含已隐藏评论的评分。</p><el-alert v-if="report&&dirty" title="筛选条件已修改，请重新查询后导出" type="warning" :closable="false" /></el-card>
    <section v-if="report" class="metrics"><el-card v-for="[key,label] in fields" :key="key" shadow="never"><small>{{ label }}</small><strong>{{ display(report.metrics[key],key) }}</strong></el-card></section>
    <el-card shadow="never" class="panel"><div class="filters"><h3>分类统计</h3><el-radio-group v-model="dimension" @change="draw"><el-radio-button value="byClub">社团</el-radio-button><el-radio-button value="byType">类型</el-radio-button><el-radio-button value="bySemester">学期</el-radio-button></el-radio-group></div><div class="charts" v-show="groups.length"><div ref="barEl" class="chart"></div><div ref="pieEl" class="chart"></div></div><el-empty v-if="!groups.length" description="暂无符合条件的已结项活动" /><el-table :data="groups"><el-table-column prop="name" label="分类" min-width="160"/><el-table-column v-for="[key,label] in fields" :key="key" :label="label" min-width="90"><template #default="{row}">{{ display(row.metrics[key],key) }}</template></el-table-column></el-table></el-card>
    <el-card v-if="report" shadow="never" class="panel"><h3>活动聚合明细</h3><el-table :data="detail" empty-text="暂无活动"><el-table-column prop="title" label="活动" min-width="160"/><el-table-column prop="clubName" label="社团" min-width="120"/><el-table-column prop="type" label="类型" width="90"/><el-table-column label="学期" min-width="130"><template #default="{row}">{{row.semesterName||'未配置学期'}}</template></el-table-column><el-table-column label="开始时间" min-width="160"><template #default="{row}">{{String(row.startAt).replace('T',' ')}}</template></el-table-column><el-table-column v-for="[key,label] in fields" :key="key" :label="label" min-width="90"><template #default="{row}">{{ display(row.metrics[key],key) }}</template></el-table-column></el-table><el-pagination v-model:current-page="page" :page-size="15" :total="report.items.length" layout="total, prev, pager, next" /></el-card>
  </main>
</template>
<style scoped>
.page{max-width:1320px;margin:auto;padding:28px}.header,.filters{display:flex;align-items:center;gap:12px;flex-wrap:wrap}.header{justify-content:space-between;margin-bottom:20px}.header small{color:#3475ce}.filters .el-select{width:205px}.hint{color:#65758a;font-size:13px}.metrics{display:grid;grid-template-columns:repeat(auto-fit,minmax(140px,1fr));gap:12px;margin:18px 0}.metrics strong{display:block;font-size:26px;margin-top:8px}.panel{margin-top:16px}.charts{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,360px),1fr));gap:12px}.chart{height:320px;min-width:0}.el-pagination{margin-top:16px;justify-content:flex-end}
</style>
