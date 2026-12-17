import request from '@/utils/request'
export const options = async () => (await request.get('/reports/options')).data
export const query = async params => (await request.get('/reports', {params})).data
export async function exportReport(params) {
  let csv
  try { csv = await request.get('/reports/export', {params, responseType:'text'}) }
  catch (e) { if(typeof e.response?.data==='string') { try { const r=JSON.parse(e.response.data); if(r.message)e.message=r.message } catch { /* non-JSON error */ } } throw e }
  const url=URL.createObjectURL(new Blob([csv],{type:'text/csv;charset=utf-8'}))
  const a=document.createElement('a'); a.href=url; a.download='club-report.csv'; document.body.appendChild(a); a.click(); a.remove(); setTimeout(()=>URL.revokeObjectURL(url),1000)
}
