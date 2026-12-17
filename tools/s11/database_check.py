"""Local MySQL backup/restore exercise and isolated test fixture setup. Never overwrite an existing DB."""
import argparse
import datetime as dt
import getpass
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess as sp
import uuid
import time

ROOT=Path(__file__).resolve().parent
BIN=Path(r'D:\MySQL\bin')
SOURCE='club_activity'
TABLES=['t_user_user','t_club_club','t_venue_venue','t_config_semester','t_activity_activity','t_signup_registration','t_signup_checkin','t_venue_booking','t_credit_record','t_feedback_review','t_club_review','t_signup_quota_request','t_message_message','t_audit_log']

def unique(prefix): return prefix+dt.datetime.now().strftime('%Y%m%d_%H%M%S')+'_'+uuid.uuid4().hex[:6]

def main():
    p=argparse.ArgumentParser();p.add_argument('mode',choices=['prepare-test','backup-restore']);p.add_argument('--bin',type=Path,default=BIN);p.add_argument('--out',type=Path);a=p.parse_args()
    pw=getpass.getpass('Local MySQL root password: ')
    env=os.environ.copy();env['MYSQL_PWD']=pw;del pw
    base=['--no-defaults','--host=127.0.0.1','--port=3306','--user=root','--default-character-set=utf8mb4']
    mysql=[str(a.bin/'mysql.exe'),*base,'--batch','--skip-column-names']
    def run(sql=None,db=None,data=None):
        cmd=mysql+([db] if db else [])+(['-e',sql] if sql else [])
        return sp.run(cmd,input=data,stdout=sp.PIPE,check=True,env=env).stdout
    def create(name):
        assert re.fullmatch(r'club_activity_s11_(test|restore)_[0-9_]+[0-9a-f]{6}',name)
        run(f'CREATE DATABASE `{name}` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci')
    if a.mode=='prepare-test':
        name=unique('club_activity_s11_test_');create(name)
        for f in ('schema.sql','indexes.sql','seed.sql'):
            data=(ROOT/'fixtures'/f).read_text(encoding='utf-8').replace('USE `club_activity`;','USE `'+name+'`;')
            run(db=name,data=data.encode('utf-8'))
        run(f"GRANT SELECT, INSERT, UPDATE, DELETE ON `{name}`.* TO 'club_app'@'localhost'")
        print('TEST_DATABASE='+name)
        print('SPRING_DATASOURCE_URL=jdbc:mysql://127.0.0.1:3306/'+name+'?serverTimezone=Asia/Shanghai&characterEncoding=UTF-8')
        print('Fresh fixture schema created; original database not modified.')
    else:
        if a.out is None: p.error('backup-restore requires --out (outside the Git project)')
        out=a.out.resolve();out.mkdir(parents=True,exist_ok=True)
        stamp=unique('club_activity_s11_restore_');dump=out/(stamp+'.sql')
        # Stop applications and tests before running, so source remains unchanged between comparisons.
        if dump.exists(): raise RuntimeError('backup already exists')
        snapshot=dt.datetime.now(dt.timezone.utc)
        sp.run([str(a.bin/'mysqldump.exe'),*base,'--single-transaction','--skip-lock-tables','--no-tablespaces','--set-gtid-purged=OFF','--result-file='+str(dump),SOURCE],check=True,env=env)
        if dump.stat().st_size==0: raise RuntimeError('empty backup')
        restore_start=time.monotonic()
        create(stamp)
        # Restore exclusively into newly created database; no --databases in dump command.
        with dump.open('rb') as f: sp.run(mysql+[stamp],stdin=f,check=True,env=env)
        results=[]
        for table in TABLES:
            sql=f'SELECT * FROM `{table}` ORDER BY id'
            source=run(sql,SOURCE);target=run(sql,stamp)
            n1=int(run(f'SELECT COUNT(*) FROM `{table}`',SOURCE));n2=int(run(f'SELECT COUNT(*) FROM `{table}`',stamp))
            results.append({'table':table,'source_count':n1,'restored_count':n2,'same_rows':hashlib.sha256(source).digest()==hashlib.sha256(target).digest()})
        restore_seconds=round(time.monotonic()-restore_start,3)
        info={'backup_started_utc':snapshot.isoformat(),'verified_restore_seconds':restore_seconds,'backup_age_seconds_at_verification':round((dt.datetime.now(dt.timezone.utc)-snapshot).total_seconds(),3),'source':SOURCE,'restored':stamp,'dump_file':dump.name,'dump_sha256':hashlib.sha256(dump.read_bytes()).hexdigest(),'tables':results,'all_match':all(x['same_rows'] and x['source_count']==x['restored_count'] for x in results)}
        (out/(stamp+'.json')).write_text(json.dumps(info,indent=2),encoding='utf-8')
        print(json.dumps(info,indent=2));print('Restore schema retained for inspection. No original data overwritten.')
        raise SystemExit(0 if info['all_match'] else 1)

if __name__=='__main__': main()
