"""Read-only local release checks: page refresh, static assets and API isolation."""
import json
from html.parser import HTMLParser
from urllib.request import build_opener, ProxyHandler, Request
from urllib.error import HTTPError
from urllib.parse import urlsplit

BASE='http://127.0.0.1:8080'
CLIENT=build_opener(ProxyHandler({}))
class Assets(HTMLParser):
    def __init__(self): super().__init__(); self.paths=[]
    def handle_starttag(self,tag,attrs):
        d=dict(attrs)
        if tag=='script' and d.get('src'): self.paths.append(d['src'])
        if tag=='link' and d.get('href') and d.get('rel') in ('stylesheet','modulepreload','icon'): self.paths.append(d['href'])

def get(path,method='GET'):
    try:
        with CLIENT.open(Request(BASE+path,method=method),timeout=15) as r: return r.status,r.headers.get('Content-Type',''),r.read()
    except HTTPError as e: return e.code,e.headers.get('Content-Type',''),e.read()

def require(condition,desc):
    if not condition: raise RuntimeError(desc)
    print('PASS:',desc)

if __name__=='__main__':
    status,ctype,index=get('/')
    require(status==200 and 'text/html' in ctype and b'id="app"' in index,'SPA root')
    for path in ['/login','/admin','/reports','/activity/19','/participation/19','/manage-participation/19']:
        s,t,b=get(path);require(s==200 and 'text/html' in t and b==index,'history refresh '+path)
    assets=Assets();assets.feed(index.decode('utf-8'))
    require(any(urlsplit(p).path.endswith('.js') for p in assets.paths),'index references JavaScript assets')
    for path in set(assets.paths):
        require(path.startswith('/') and not path.startswith('//'),'same-origin asset '+path)
        s,t,b=get(path);require(s==200 and 'text/html' not in t and bool(b),'asset served '+path)
    for path in ['/api/reports','/api/session','/api/health/database']:
        s,t,b=get(path);require(s==401 and 'json' in t,'unauthenticated API protected '+path)
    s,t,b=get('/api/session/csrf');require(s==200 and json.loads(b).get('code')=='OK','public CSRF endpoint')
    s,t,b=get('/api/s12-unknown');require(s in (401,403,404) and 'text/html' not in t,'unknown API not forwarded')
    print('PASS: release smoke checks; run S11 authenticated security and browser workflow separately.')
