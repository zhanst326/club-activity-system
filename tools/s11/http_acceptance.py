"""Local-only live HTTP security checks and 100-concurrency read-only benchmark (stdlib)."""
import argparse
import concurrent.futures as cf
import csv
import getpass
import http.cookiejar
import json
import math
from pathlib import Path
import threading
import time
import urllib.error
import urllib.request

BASE = 'http://127.0.0.1:8080'

def client():
    return urllib.request.build_opener(urllib.request.ProxyHandler({}), urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))

def req(c, path, method='GET', body=None, headers=None):
    data = None if body is None else json.dumps(body).encode()
    h = {'Accept': 'application/json', **(headers or {})}
    if data is not None: h['Content-Type'] = 'application/json'
    r = urllib.request.Request(BASE + path, data=data, headers=h, method=method)
    try:
        with c.open(r, timeout=30) as resp: return resp.status, resp.read()
    except urllib.error.HTTPError as e: return e.code, e.read()

def parsed(result, expected=200):
    status, body = result
    if status != expected: raise RuntimeError(f'expected HTTP {expected}, received {status}')
    obj = json.loads(body)
    if expected == 200 and obj.get('code') != 'OK': raise RuntimeError('business response is not OK')
    return obj

def csrf(c):
    obj = parsed(req(c, '/api/session/csrf'))['data']
    return {obj['headerName']: obj['token']}

def login(account, password, role):
    c = client()
    obj = parsed(req(c, '/api/session', 'POST', {'account':account,'password':password}, csrf(c)))['data']
    if obj['role'] != role: raise RuntimeError('wrong login role')
    return c

def expect(c, path, code, method='GET', body=None, headers=None):
    parsed(req(c,path,method,body,headers),code)

def security(pw):
    anon=client(); expect(anon,'/api/reports',401); expect(anon,'/api/session',401)
    expect(anon,'/api/session',403,'POST',{'account':'STUDENT001','password':pw})
    student=login('STUDENT001',pw,'STUDENT'); leader=login('LEADER001',pw,'LEADER'); admin=login('ADMIN001',pw,'ADMIN')
    try:
        for path in ['/api/reports','/api/reports/export','/api/club-reviews','/api/quota-requests','/api/activities/admin','/api/venues','/api/credits/anomalies']:
            expect(student,path,403)
        expect(leader,'/api/credits/anomalies',403)
        # Cross-club ID selected from actual server-authorized options, not guessed.
        all_clubs=parsed(req(admin,'/api/reports/options'))['data']['clubs']
        own={x['id'] for x in parsed(req(leader,'/api/reports/options'))['data']['clubs']}
        foreign=next((x['id'] for x in all_clubs if x['id'] not in own),None)
        if foreign is None: raise RuntimeError('no foreign club for scope check')
        for path in ['/api/reports','/api/reports/export']:
            expect(leader,f'{path}?clubId={foreign}',403)
        report=parsed(req(admin,'/api/reports'))['data']
        metrics=report['metrics']; items=report['items']
        for key in ['activityCount','registrationCount','checkinCount','netPoints','reviewCount','ratingSum']:
            if metrics[key] != sum(x['metrics'][key] for x in items): raise RuntimeError('report metric mismatch: '+key)
        status,body=req(admin,'/api/reports/export')
        if status != 200: raise RuntimeError('export failed')
        # Check headers/known fixture accounts, not arbitrary comment text in legitimate titles.
        content=body.decode('utf-8-sig'); rows=list(csv.reader(content.splitlines()))
        if not rows or any(a in content for a in ('STUDENT001','STUDENT002','credential_hash','code_cipher')): raise RuntimeError('review export for sensitive fields')
        total=next((r for r in rows if r and r[0]=='总计'),None)
        if total is None or list(map(int,total[2:7])) != [metrics[k] for k in ['activityCount','registrationCount','checkinCount','netPoints','reviewCount']]: raise RuntimeError('CSV total mismatch; avoid concurrent writes during checks')
        if (total[7] != '未评价' if metrics['avgRating'] is None else float(total[7]) != float(metrics['avgRating'])): raise RuntimeError('CSV rating mismatch')
        expect(student,'/api/session/logout',200,'POST',headers=csrf(student))
        expect(student,'/api/session',401)
        print('PASS: HTTP authentication, role/scope denial, CSRF, logout, report aggregates and export smoke checks')
    finally:
        for c in (leader,admin):
            try: req(c,'/api/session/logout','POST',headers=csrf(c))
            except Exception: pass

def run_load(pw, workers, rounds, out):
    # Separate cookie jar per worker; logins excluded from read latency.
    clients=[]
    try:
        for i in range(workers): clients.append(login('STUDENT001',pw,'STUDENT'))
        admin=login('ADMIN001',pw,'ADMIN')
        try:
            parsed(req(admin,'/api/reports')) # warmup
            for c in clients: parsed(req(c,'/api/activities?page=1&size=10'))
            paths=['/api/activities?page=1&size=10','/api/clubs?page=1&pageSize=10','/api/messages?page=1&size=10','/api/me/credits']
            records=[]
            def timed(c,path):
                start=time.perf_counter(); ok=False; code='ERROR'
                try:
                    response=req(c,path); code=response[0]; parsed(response); ok=True
                except Exception: pass
                return (path,round((time.perf_counter()-start)*1000,3),code,ok)
            with cf.ThreadPoolExecutor(max_workers=workers) as pool:
                for r in range(rounds):
                    barrier=threading.Barrier(workers)
                    def task(i):
                        barrier.wait(timeout=45)
                        return timed(clients[i],paths[(i+r)%len(paths)])
                    records.extend(pool.map(task,range(workers)))
                    print(f'round {r+1}/{rounds} complete',flush=True)
            # Report measured separately, single request at a time.
            reports=[timed(admin,'/api/reports') for _ in range(10)]
            out.mkdir(parents=True,exist_ok=True)
            with (out/'latency.csv').open('w',newline='',encoding='utf-8-sig') as f:
                w=csv.writer(f);w.writerow(['path','ms','http_status','ok']);w.writerows(records+reports)
            def p95(rs):
                a=sorted(r[1] for r in rs);return a[math.ceil(.95*len(a))-1]
            failed=sum(not r[3] for r in records+reports)
            slowest=max(r[1] for r in reports)
            summary={'concurrency':workers,'rounds':rounds,'common_requests':len(records),'failures':failed,'common_p95_ms':p95(records),'common_per_endpoint_p95_ms':{p:p95([r for r in records if r[0]==p]) for p in paths if any(r[0]==p for r in records)},'report_max_ms':slowest,'report_activity_count':parsed(req(admin,'/api/reports'))['data']['metrics']['activityCount']}
            summary['meets_sample_thresholds']=failed==0 and workers==100 and p95(records)<=2000 and slowest<=5000
            (out/'performance.json').write_text(json.dumps(summary,ensure_ascii=False,indent=2),encoding='utf-8')
            print(json.dumps(summary,ensure_ascii=False,indent=2))
            return summary['meets_sample_thresholds']
        finally:
            try: req(admin,'/api/session/logout','POST',headers=csrf(admin))
            except Exception: pass
    finally:
        for c in clients:
            try: req(c,'/api/session/logout','POST',headers=csrf(c))
            except Exception: pass

def main():
    p=argparse.ArgumentParser();p.add_argument('mode',choices=['security','load']);p.add_argument('--workers',type=int,default=100,choices=range(1,101),metavar='1..100');p.add_argument('--rounds',type=int,default=5,choices=range(1,21),metavar='1..20');p.add_argument('--out',type=Path,default=Path('s11-evidence'));a=p.parse_args()
    pw=getpass.getpass('Local demo account password: ')
    if a.mode=='security': security(pw)
    else: raise SystemExit(0 if run_load(pw,a.workers,a.rounds,a.out) else 1)

if __name__=='__main__': main()
