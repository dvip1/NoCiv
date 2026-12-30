"""Uses a screen like a player and says what is wrong with it.
    python3 make/look.py map/unit                                    checks: errors, missing pictures, words cut off or too small
    python3 make/look.py city hover:1430,272 shot:/tmp/a.png click:1340,870 wait:1 key:Escape where shot:/tmp/b.png
steps: click:x,y  hover:x,y  wheel:x,y,amount  key:Name  wait:seconds  shot:file  where (prints the address)  text:Words (is it on the screen)  js:expression
Points on a screen of 1600 x 900. SIZE=1280,720 for a small window. Several screens: python3 make/look.py --all [id …]. Only pictures: make/shot.sh"""
import subprocess,sys,json,urllib.request,time,base64,os,tempfile,shutil,fcntl,re,socket
import websocket
W,H=map(int,os.environ.get('SIZE','1600,900').split(','))
def browser():
    """Chrome or Chromium: CHROME=/path, else whatever is installed, also the one of Playwright"""
    import glob
    for b in [os.environ.get('CHROME'),*map(shutil.which,('google-chrome','chromium','chromium-browser')),*sorted(glob.glob(os.path.expanduser('~/.cache/ms-playwright/chromium-*/chrome-linux*/chrome'))+glob.glob('/opt/pw-browsers/chromium-*/chrome-linux*/chrome'))]:
        if b and os.path.exists(b): return [b]+(['--no-sandbox'] if os.geteuid()==0 else [])
    sys.exit('No Chrome or Chromium. The pictures of all screens are in pictures/.')
CHECK=r'''(()=>{const S=document.getElementById('stage').getBoundingClientRect(),k=S.width/1600,out=[],seen=new Set();const say=(e,w)=>{const t=(e.textContent||'').trim().slice(0,44),p=e.closest('[data-part]'),m=w+': "'+t+'"'+(p?' in '+p.dataset.part+' ('+p.dataset.file+')':'');if(!seen.has(m)){seen.add(m);out.push(m)}}
const clip=e=>{let r={l:S.left,t:S.top,r:S.right,b:S.bottom,s:false};for(let p=e.parentElement;p&&p.id!='stage';p=p.parentElement){const c=getComputedStyle(p);if(c.overflow!='visible'||c.overflowX!='visible'){const b=p.getBoundingClientRect();r={l:Math.max(r.l,b.left),t:Math.max(r.t,b.top),r:Math.min(r.r,b.right),b:Math.min(r.b,b.bottom),s:r.s||/scroll|auto/.test(c.overflowX+c.overflowY)}}}return r}
for(const e of document.querySelectorAll('#stage *')){const own=[...e.childNodes].some(n=>n.nodeType==3&&n.textContent.trim());if(!own)continue;const c=getComputedStyle(e);if(c.visibility=='hidden'||c.display=='none'||+c.opacity==0)continue;const g=document.createRange();g.selectNodeContents(e);const b=g.getBoundingClientRect();if(!b.width)continue
 const f=parseFloat(c.fontSize);if(f<14&&!/^[◀▶✕·•\s]+$/.test(e.textContent)&&!e.closest('.citylabel'))say(e,'letters of only '+f+' points')
 const q=clip(e);if(!q.s&&(b.right>q.r+1||b.left<q.l-1||b.bottom>q.b+3||b.top<q.t-3))say(e,'cut off')
 const x=e.closest('.key,.nameplate,.well,.board');if(x&&!/hidden|scroll/.test(getComputedStyle(x).overflowX)&&!e.closest('.tech')){const y=x.getBoundingClientRect();if(b.right>y.right+1||b.left<y.left-1)say(e,'wider than its '+(x.dataset.part||x.className))}
 let o=e;while(o&&o.id!='stage'){const z=getComputedStyle(o);if((z.overflowX=='hidden')&&o.scrollWidth>o.clientWidth+1&&z.textOverflow=='ellipsis'){say(e,'shortened with …');break}o=o.parentElement}}
return out})()'''
def session(run):
    for i in (1,2,3):
        l=open(f'/tmp/nociv-shot-{i}.lock','w')
        try: fcntl.flock(l,fcntl.LOCK_EX|fcntl.LOCK_NB);break
        except BlockingIOError:
            if i==3: fcntl.flock(l,fcntl.LOCK_EX)
    d=tempfile.mkdtemp();q=socket.socket();q.bind(('127.0.0.1',0));port=q.getsockname()[1];q.close()
    p=subprocess.Popen([*browser(),'--headless=new',f'--remote-debugging-port={port}','--remote-allow-origins=*',f'--user-data-dir={d}','--no-first-run',f'--window-size={W},{H}','--hide-scrollbars','about:blank'],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
    try:
        for _ in range(60):
            try: t=[x for x in json.load(urllib.request.urlopen(f'http://127.0.0.1:{port}/json')) if x['type']=='page'][0];break
            except Exception: time.sleep(.25)
        ws=websocket.create_connection(t['webSocketDebuggerUrl'],timeout=30);n=[0];err=[]
        def c(m,**k):
            n[0]+=1;me=n[0];ws.send(json.dumps(dict(id=me,method=m,params=k)))
            while 1:
                r=json.loads(ws.recv());w=r.get('method')
                if w=='Runtime.exceptionThrown': x=r['params']['exceptionDetails'];err.append('error: '+(x.get('exception',{}).get('description') or x.get('text',''))[:400])
                elif w=='Runtime.consoleAPICalled' and r['params']['type']=='error': err.append('error: '+' '.join(str(a.get('description') or a.get('value')) for a in r['params']['args'])[:400])
                elif w=='Log.entryAdded' and r['params']['entry']['level']=='error': err.append('missing: '+r['params']['entry'].get('url','')+' '+r['params']['entry']['text'][:80])
                if r.get('id')==me: return r.get('result',{})
        c('Emulation.setDeviceMetricsOverride',width=W,height=H,deviceScaleFactor=1,mobile=False);c('Runtime.enable');c('Log.enable');c('Page.enable');run(c,err)
    finally:
        p.terminate()
        try: p.wait(5)
        except Exception: p.kill()
        shutil.rmtree(d,ignore_errors=True)
ev=lambda c,e:c('Runtime.evaluate',expression=e,returnByValue=True,awaitPromise=True).get('result',{}).get('value')
def opened(c,a): c('Page.navigate',url='about:blank');c('Page.navigate',url=f'http://localhost:8150/?still#{a}');ev(c,READY)
# until the page is drawn and every picture and letter of it is loaded, at most 12 seconds
READY=r'''(async()=>{const T=performance.now(),wait=ms=>new Promise(r=>setTimeout(r,ms)),urls=()=>{const u=new Set();for(const e of document.querySelectorAll('body *')){for(const w of[null,'::before','::after']){const c=getComputedStyle(e,w);for(const s of[c.backgroundImage,c.maskImage,c.borderImageSource])for(const m of(s||'').matchAll(/url\("([^"]+)"\)/g))if(!m[1].startsWith('data:'))u.add(m[1])}if(e.tagName=='IMG'&&e.src)u.add(e.src)}return u}
while(performance.now()-T<8000&&!document.querySelector('#stage *'))await wait(50)
await document.fonts.ready;const done=new Set();for(;;){const next=[...urls()].filter(u=>!done.has(u));if(!next.length&&done.size)break;if(performance.now()-T>12000)break;await Promise.race([wait(6000),Promise.all(next.map(u=>{done.add(u);const i=new Image();i.src=u;return i.decode().catch(()=>0)}))]);await wait(150)}
await wait(250);await new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r)));return Math.round(performance.now()-T)})()'''
K=W/1600
def mouse(c,x,y,click):
    x*=K;y*=K;c('Input.dispatchMouseEvent',type='mouseMoved',x=x,y=y);time.sleep(.05)
    if click:
        for k in('mousePressed','mouseReleased'): c('Input.dispatchMouseEvent',type=k,x=x,y=y,button='left',clickCount=1)
    time.sleep(.3)
if __name__=='__main__':
    A=sys.argv[1:]
    if not A: print(__doc__);sys.exit()
    if A[0]=='--all':
        s=open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'../screens/index.js')).read();R=[]
        for i,st in re.findall(r"\{id:'([\w-]+)'.*?states:\{(.*?)\}",s):
            if A[1:] and i not in A[1:]: continue
            R+=[i+('/'+k if k else '') for k in re.findall(r"(?:^|,)'?([\w/-]*)'?:'",st)]
        def run(c,err):
            bad=0
            for r in R:
                del err[:];opened(c,r);w=(ev(c,CHECK) or [])+err;bad+=bool(w);print(('ok   ' if not w else 'LOOK ')+r)
                for x in dict.fromkeys(w): print('      ',x)
            print(len(R),'states,',bad,'to look at')
        session(run);sys.exit()
    if A[0]=='--shots':   # --shots folder map map/unit …: only pictures, named map.png, map-unit.png …
        def run(c,err):
            for a in A[2:]: opened(c,a);open(os.path.join(A[1],a.replace('/','-')+'.png'),'wb').write(base64.b64decode(c('Page.captureScreenshot')['data']))
        os.makedirs(A[1],exist_ok=True);session(run);sys.exit()
    def run(c,err):
        opened(c,A[0])
        for s in A[1:] or ['check']:
            k,_,v=s.partition(':')
            if k in('click','hover'): x,y=map(float,v.split(','));mouse(c,x,y,k=='click')
            elif k=='wheel': x,y,a=map(float,v.split(','));c('Input.dispatchMouseEvent',type='mouseWheel',x=x*K,y=y*K,deltaX=0,deltaY=a);time.sleep(.3)
            elif k=='key': c('Input.dispatchKeyEvent',type='keyDown',key=v);c('Input.dispatchKeyEvent',type='keyUp',key=v);time.sleep(.3)
            elif k=='wait': time.sleep(float(v))
            elif k=='shot': open(v,'wb').write(base64.b64decode(c('Page.captureScreenshot')['data']));print('picture:',v)
            elif k=='where': print('address:',ev(c,'location.hash'))
            elif k=='text': print(('ok   ' if ev(c,"document.getElementById('stage').textContent.includes(%s)"%json.dumps(v)) else 'NOT THERE ')+v)
            elif k=='js': print(ev(c,v))
        w=(ev(c,CHECK) or [])+err;print('nothing wrong' if not w else '\n'.join(dict.fromkeys(w)))
    session(run)
