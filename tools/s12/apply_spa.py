"""Add only explicit SPA GET/HEAD allow rules, preserving local security changes."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
FILE = ROOT / 'backend/src/main/java/com/campus/club/config/SecurityConfig.java'
ANCHOR = '.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()'
MARK = '// S12: public SPA shell/static assets only; API authorization unchanged.'
PATHS = [ '/', '/index.html', '/favicon.ico', '/assets/**', '/login', '/activities', '/leader', '/admin', '/clubs', '/venues', '/activity-list', '/activity/{id}', '/manage-activities', '/activity-approvals', '/messages', '/participation/{id}', '/my-registrations', '/manage-participation/{id}', '/my-quotas', '/quota-approvals', '/my-credits', '/credit-corrections', '/reviews', '/reports' ]

def patch(text):
    if MARK in text:
        print('S12 allowlist already present; inspect git diff if needed.')
        return text
    if text.count(ANCHOR) != 1 or '.anyRequest().denyAll()' not in text:
        raise SystemExit('Unexpected SecurityConfig structure; no change made. Review local file.')
    groups = [PATHS[i:i+5] for i in range(0,len(PATHS),5)]
    args = ',\n                                '.join(', '.join('"'+p+'"' for p in group) for group in groups)
    lines = [MARK] + [f'.requestMatchers(HttpMethod.{method}, {args}).permitAll()' for method in ('GET','HEAD')]
    return text.replace(ANCHOR, ANCHOR+'\n                        '+'\n                        '.join(lines),1)

if __name__ == '__main__':
    original = FILE.read_bytes()
    text = original.decode('utf-8-sig')
    updated = patch(text)
    if updated != text:
        # Preserve the original line ending format and optional BOM.
        if b'\r\n' in original:
            updated = updated.replace('\r\n','\n').replace('\n','\r\n')
        FILE.write_bytes((b'\xef\xbb\xbf' if original.startswith(b'\xef\xbb\xbf') else b'') + updated.encode('utf-8'))
        print('S12 SPA allowlist added. Review git diff before compiling.')
