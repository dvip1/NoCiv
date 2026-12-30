"""Shows the prototype at http://localhost:8150 and reloads the page when a file changes. Only reachable from this computer.
It writes one file: data/edits.json, what you moved or changed with the edit mode (key E)."""
import http.server,json,os
D=os.path.dirname(os.path.abspath(__file__));EDITS=os.path.join(D,'data','edits.json')
def stamp():
    t=0
    for d,dirs,files in os.walk(D):
        dirs[:]=[x for x in dirs if x not in('make','overview','painted','relief','flat') and not x.startswith('.')]   # hundreds of pictures that hardly change
        for f in files:
            q=os.path.join(d,f)
            if q!=EDITS and f.rsplit('.',1)[-1] in('js','css','html','json','png','jpg','webp'):
                try: t=max(t,os.stat(q).st_mtime_ns)
                except OSError: pass
    return str(t)
class H(http.server.SimpleHTTPRequestHandler):
    def __init__(self,*a): super().__init__(*a,directory=D)
    def reply(self,b,code=200): self.send_response(code);self.send_header('Content-Length',str(len(b)));self.end_headers();self.wfile.write(b)
    def do_GET(self):
        if self.path=='/stamp': self.reply(stamp().encode())
        elif self.path=='/edits': self.reply(open(EDITS,'rb').read() if os.path.exists(EDITS) else b'{}')
        else: super().do_GET()
    def do_POST(self):
        n=int(self.headers.get('Content-Length',0))
        if self.path!='/edits' or n>1_000_000 or self.headers.get('Origin') not in('http://localhost:8150','http://127.0.0.1:8150'): return self.reply(b'no',403)
        d=json.loads(self.rfile.read(n));assert isinstance(d,dict)
        with open(EDITS+'.new','w') as f: json.dump(d,f,indent=1,ensure_ascii=False)
        os.replace(EDITS+'.new',EDITS);self.reply(b'ok')
    def end_headers(self): self.send_header('Cache-Control','no-store');super().end_headers()
    def log_message(self,*a): pass
if __name__=='__main__': http.server.ThreadingHTTPServer(('127.0.0.1',8150),H).serve_forever()
