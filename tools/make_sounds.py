"""Every alarm sound is synthesised here from maths, so the app owns them outright."""
import numpy as np, subprocess, sys, os, wave
R=44100; out=sys.argv[1]; rng=np.random.default_rng(2027)
def env(n,a=.005,d=3.): t=np.arange(n)/R; return np.minimum(1,t/a)*np.exp(-d*t)
def add(b,s,t,g=1.):
    i=int(t*R); idx=(i+np.arange(len(s)))%len(b); b[idx]+=g*s      # wraps, so loops are seamless
def tone(f,l,h,d,a=.005):
    t=np.arange(int(l*R))/R; s=sum(g*np.sin(2*np.pi*f*m*t)*np.exp(-d*(m**.6-1)*t) for m,g in h); return s*env(len(t),a,d)
N=lambda m:440*2**((m-69)/12)
def buf(s): return np.zeros(int(s*R))
def chimes():
    b=buf(9.6); H=[(1,1),(2.76,.35),(5.4,.12)]
    for i,m in enumerate([72,76,79,84,83,79,76,74, 72,77,81,84,86,84,79,76]): add(b,tone(N(m),2.6,H,2.),i*.6,.5)
    return b
def marimba():
    b=buf(6.4); H=[(1,1),(4,.3),(9.2,.08)]
    for i,m in enumerate([60,67,72,67,64,72,76,72,65,69,77,69,67,74,79,74]*2): add(b,tone(N(m),.7,H,7),i*.2,.6)
    for i,m in enumerate([48,52,53,55]*2): add(b,tone(N(m),1.2,H,4),i*.8,.6)
    return b
def birds():
    b=buf(9.)
    for k in range(26):
        t0=rng.uniform(0,9); base=rng.uniform(2300,4200)
        for j in range(rng.integers(2,6)):
            l=rng.uniform(.06,.15); n=int(l*R); t=np.arange(n)/n
            f=base*(1+.22*np.sin(np.pi*t*rng.uniform(.8,2))*rng.choice([-1,1])); s=np.sin(2*np.pi*np.cumsum(f)/R)*np.sin(np.pi*t)**1.4
            add(b,s,t0+j*(l+.04),rng.uniform(.25,.7))
    return b
def beep():
    b=buf(2.)
    for i in range(4):
        t=np.arange(int(.1*R))/R; s=np.tanh(3*np.sin(2*np.pi*2048*t))*np.minimum(1,np.minimum(t,.1-t)/.003); add(b,s,i*.2,.7)
    return b
def bell():
    b=buf(8.); H=[(.5,.5),(1,1),(1.19,.6),(1.5,.45),(2,.5),(2.74,.3),(4.1,.15)]
    for i,m in enumerate([64,60,62,55]*2): add(b,tone(N(m),4.,H,1.1),i,.45)
    return b
def siren():
    b=buf(4.); t=np.arange(len(b))/R; f=900+420*np.sin(2*np.pi*t*.5*2-np.pi/2); return np.tanh(2.6*np.sin(2*np.pi*np.cumsum(f)/R))*.8
def arcade():
    b=buf(4.8)
    for i,m in enumerate([72,76,79,84,79,76,74,77,81,86,81,77,71,74,79,83,79,74,72,79,84,88,84,79]*2):
        t=np.arange(int(.095*R))/R; s=np.sign(np.sin(2*np.pi*N(m)*t))*np.minimum(1,(.095-t)/.02); add(b,s,i*.1,.4)
    return b
def pulse():
    b=buf(6.4)
    for i in range(16):
        m=[45,45,48,43][i//4]; t=np.arange(int(.36*R))/R
        s=sum(np.sin(2*np.pi*N(m)*k*t)/k*np.exp(-t*k*1.6) for k in range(1,14)); add(b,s*np.minimum(1,t/.004)*np.exp(-3*t),i*.4,.6)
        n=int(.05*R); add(b,rng.normal(0,1,n)*np.exp(-np.arange(n)/R*70),i*.4+.2,.3)
        if i%2: add(b,tone(N(m+36),.6,[(1,1),(2,.4)],5),i*.4,.35)
    return b

# ---------- instruments
def pluck(f,l=1.6,b=.996):                      # Karplus-Strong string
    n=int(R/f); x=rng.uniform(-1,1,n); o=np.empty(int(l*R)); k=0
    while k<len(o):
        m=min(n,len(o)-k); o[k:k+m]=x[:m]; x=b*.5*(x+np.roll(x,-1)); k+=n
    return o*np.minimum(1,np.arange(len(o))[::-1]/800)
PIANO=[(1,1),(2,.5),(3,.28),(4,.16),(5,.09),(6,.05)]; BOX=[(1,1),(3.9,.3),(10.6,.08)]; KAL=[(1,1),(2.9,.18),(5.8,.08)]
def piano(m,l=1.6): return tone(N(m),l,PIANO,2.6)
def lead(m,l,d=.5):
    t=np.arange(int(l*R))/R; p=(t*N(m)+.004*np.sin(2*np.pi*5.5*t))%1; return ((p<d)*2.-1)*.5*np.minimum(1,np.minimum(t/.006,(l-t)/.03))
def kick():
    t=np.arange(int(.28*R))/R; return np.sin(2*np.pi*(48*t+(1-np.exp(-t*38))*3.2))*np.exp(-9*t)
def snare():
    t=np.arange(int(.18*R))/R; return (rng.normal(0,.5,len(t))+.5*np.sin(2*np.pi*190*t))*np.exp(-20*t)
def hat():
    t=np.arange(int(.05*R))/R; x=rng.normal(0,.5,len(t)); return np.diff(x,prepend=0)*np.exp(-70*t)
def noise(l,lo,hi):
    n=int(l*R); X=np.fft.rfft(rng.normal(0,1,n)); f=np.fft.rfftfreq(n,1/R); X*=1/(1+(lo/np.maximum(f,1))**4)/(1+(f/hi)**4); x=np.fft.irfft(X,n); return x/np.abs(x).max()
def tune(notes,beat,inst,bass=None,tail=1.):     # notes: (midi or None, beats)
    L=sum(d for _,d in notes)*beat; b=buf(L+tail*0); t=0
    for m,d in notes:
        if m: add(b,inst(m,d*beat),t,.55)
        t+=d*beat
    if bass:
        t=0
        for m,d in bass:
            if m: add(b,inst(m,d*beat),t,.4)
            t+=d*beat
    return b
pn=lambda m,l: piano(m,max(l*1.6,.5)); bx=lambda m,l: tone(N(m),max(1.4,l),BOX,3.2); ld=lambda m,l: lead(m,l*.92)
# ---------- gentle
def musicbox(): return tune([(x,1) for x in (84,79,76,79,83,79,74,79,81,76,72,76,79,83,86,83)],.32,bx,[(60,4),(55,4),(57,4),(55,4)])
def kalimba():
    b=buf(6.4)
    for i,m in enumerate((67,71,74,79,78,74,71,74,64,67,71,76,74,71,67,71)): add(b,tone(N(m),1.2,KAL,4.5),i*.4+(.05 if i%2 else 0),.6)
    return b
def harp():
    b=buf(8.)
    for c,ch in enumerate(((48,55,60,64,67,72,76,79),(45,52,57,60,64,69,72,76),(41,48,53,57,60,65,69,72),(43,50,55,59,62,67,71,74))):
        for i,m in enumerate(ch): add(b,pluck(N(m),2.2,.998),c*2+i*.14,.5)
    return b
def guitar():
    b=buf(7.2); P=((52,59,64,67,64,59),(48,55,60,64,60,55),(43,50,55,59,55,50),(50,57,62,66,62,57))
    for c in range(4):
        for i,m in enumerate(P[c]): add(b,pluck(N(m+12 if i else m),1.8,.997),c*1.8+i*.3,.55)
    return b
def crystal():
    b=buf(8.)
    for i,m in enumerate((88,91,95,93,86,90,88,83)): add(b,tone(N(m),3.5,[(1,1),(2.01,.4),(3.03,.2)],1.4,.05),i,.4)
    return b
def warmpad():
    b=buf(12.)
    for c,ch in enumerate(((57,60,64,71),(53,57,60,67),(48,55,64,67),(55,59,62,69))):
        for m in ch:
            t=np.arange(int(4.2*R))/R; add(b,sum(np.sin(2*np.pi*N(m)*k*t*(1+.0015*k))/k**1.6 for k in range(1,6))*np.sin(np.pi*t/4.2)**.7,c*3,.25)
        add(b,tone(N(ch[-1]+12),2,BOX,2),c*3+1.5,.35)
    return b
# ---------- classical, public domain, played by this script
def elise(): return tune([(76,1),(75,1),(76,1),(75,1),(76,1),(71,1),(74,1),(72,1),(69,2),(None,1),(60,1),(64,1),(69,1),(71,2),(None,1),(64,1),(68,1),(71,1),(72,2),(None,1),(64,1),(76,1),(75,1),(76,1),(75,1),(76,1),(71,1),(74,1),(72,1),(69,2),(None,1),(60,1),(64,1),(69,1),(71,2),(None,1),(64,1),(72,1),(71,1),(69,4)],.2,pn,[(None,8),(45,1),(52,1),(57,1),(None,3),(40,1),(52,1),(56,1),(None,3),(45,1),(52,1),(57,1),(None,11),(45,1),(52,1),(57,1),(None,3),(40,1),(52,1),(56,1),(None,3),(45,1),(52,1),(57,1)])
def ode(): return tune([(76,1),(76,1),(77,1),(79,1),(79,1),(77,1),(76,1),(74,1),(72,1),(72,1),(74,1),(76,1),(76,1.5),(74,.5),(74,2),(76,1),(76,1),(77,1),(79,1),(79,1),(77,1),(76,1),(74,1),(72,1),(72,1),(74,1),(76,1),(74,1.5),(72,.5),(72,2)],.4,pn,[(48,2),(55,2)]*7+[(55,2),(48,2)])
def morningmood(): return tune([(x,1) for x in (79,76,74,72,74,76,79,76,74,72)]+[(74,.5),(76,.5),(74,.5),(76,.5)]+[(x,1) for x in (79,76,79,81,76,81,79,76,74,72)]+[(None,2)],.34,bx,[(48,6),(48,6),(45,6),(48,6)])
def spring(): return tune([(72,1),(76,1),(76,1),(76,1),(74,.5),(72,.5),(79,3),(79,.5),(77,.5),(76,1),(76,1),(76,1),(74,.5),(72,.5),(79,3),(79,.5),(77,.5),(76,1),(77,.5),(79,.5),(77,1),(76,1),(74,1),(71,1),(67,2)],.3,lambda m,l:pluck(N(m),max(l*1.5,.5),.996),[(48,4),(48,4),(48,4),(48,4),(43,4),(43,4)][:6])
def canon():
    B=[50,45,47,42,43,38,43,45]; return tune([(x,1) for x in (78,76,74,73,71,69,71,73)]+[(x,.5) for x in (74,78,81,79,78,74,78,76,74,71,74,81,79,83,81,79)],.72,pn,[(x,1) for x in B]*2)
def jingle(): return tune([(76,1),(76,1),(76,2),(76,1),(76,1),(76,2),(76,1),(79,1),(72,1.5),(74,.5),(76,4),(77,1),(77,1),(77,1.5),(77,.5),(77,1),(76,1),(76,1),(76,.5),(76,.5),(79,1),(79,1),(77,1),(74,1),(72,4)],.25,bx,[(48,4)]*4+[(53,4),(48,4),(55,4),(48,4)])
# ---------- nature
def ocean():
    x=noise(12,60,1400); t=np.arange(len(x))/len(x); y=x*(.25+.75*np.sin(2*np.pi*t*2)**4)
    for k in range(6): add(y,birdcall(1500+200*rng.uniform(-1,1)),rng.uniform(0,11),.18)
    return y
def birdcall(f0):
    l=.32; t=np.arange(int(l*R))/R; f=f0*(1-.35*t/l); return np.sin(2*np.pi*np.cumsum(f)/R+3*np.sin(2*np.pi*28*t))*np.sin(np.pi*t/l)
def rain():
    b=noise(10,500,9000)*.35
    for _ in range(420): f=rng.uniform(1200,5200); t=np.arange(int(.03*R))/R; add(b,np.sin(2*np.pi*f*t*(1+4*t))*np.exp(-150*t),rng.uniform(0,10),rng.uniform(.1,.6))
    return b
def rooster():
    b=buf(5.)
    for r0,g in ((.1,1.),(2.6,.9)):
        t0=r0
        for l,a,z in ((.16,520,700),(.13,700,760),(.2,640,900),(1.0,950,560)):
            t=np.arange(int(l*R))/R; f=a+(z-a)*(t/l)**(1.6 if l>.5 else 1); ph=2*np.pi*np.cumsum(f*(1+.012*np.sin(2*np.pi*22*t)))/R
            add(b,np.tanh(sum(np.sin(k*ph)/k**.7 for k in range(1,9)))*np.minimum(1,np.minimum(t/.02,(l-t)/.06)),t0,g); t0+=l+.05
    return b
def cuckoo():
    b=noise(6,200,2500)*.05
    for t in (0,1.5,3,4.5): add(b,tone(N(79),.35,[(1,1),(2,.08)],2,.03),t,.8); add(b,tone(N(75),.5,[(1,1),(2,.08)],2,.03),t+.45,.8)
    return b
def stream():
    b=noise(10,300,3000)*.4
    for _ in range(160): f=rng.uniform(500,1500); t=np.arange(int(.07*R))/R; add(b,np.sin(2*np.pi*f*(t+3*t*t))*np.sin(np.pi*t/.07),rng.uniform(0,10),.3)
    for k in range(7): add(b,birdcall(3200),k*1.4+.3,.22)
    return b
# ---------- energetic
def drums(b,beat,bars,four=True):
    for i in range(bars*4):
        if four or i%2==0: add(b,kick(),i*beat,.9)
        if i%2: add(b,snare(),i*beat,.6)
        add(b,hat(),i*beat+beat/2,.6)
def dance():
    q=.46; b=buf(q*16); drums(b,q,4)
    for i in range(32):
        r=(45,41,48,43)[i//8]
        if i%4: add(b,lead(r,q*.42,.3),i*q/2,.5)
        add(b,lead(r+24+(0,7,12,16 if r in(41,48,43) else 15)[i%4],q*.3,.25),i*q/2,.35)
    return b
def funk():
    q=.52; b=buf(q*16); drums(b,q,4,False)
    for i,m in enumerate((40,None,40,43,None,45,None,47)*4):
        if m: add(b,pluck(N(m),.35,.99),i*q/2,1.)
    for i in range(8):
        for m in (64,67,71,74): add(b,tone(N(m),.16,PIANO,8),i*q*2+q*1.5,.25)
    return b
def march():
    q=.42; b=tune([(67,1),(67,.5),(67,.5),(72,2),(67,1),(72,1),(76,2),(72,.5),(76,.5),(79,2),(76,1),(72,2),(67,2)],q,ld)
    for i in range(int(len(b)/R/q*2)): add(b,snare(),i*q/2,.45 if i%2 else .7)
    return b
def dhol():
    b=buf(4.8)
    for i,x in enumerate('D.tkD.tkDD.kD.tk'*2):
        t=np.arange(int(.35*R))/R
        if x=='D': add(b,np.sin(2*np.pi*(70*t+(1-np.exp(-t*25))*2))*np.exp(-7*t),i*.15,1.)
        if x in 'tk': add(b,(np.sin(2*np.pi*(410 if x=='t' else 330)*t)+rng.normal(0,.3,len(t)))*np.exp(-32*t),i*.15,.7)
        if x=='.': add(b,hat(),i*.15,.8)
    return b
# ---------- loud
def twinbell():
    b=buf(3.)
    for i in range(48): add(b,tone(2350 if i%2 else 2780,.3,[(1,1),(1.51,.6),(2.3,.5),(3.4,.3)],9,.001),i*.0417,.6)
    return b
def buzzer():
    b=buf(1.6); 
    for t0 in (0,.8): t=np.arange(int(.5*R))/R; add(b,np.tanh(4*(np.sin(2*np.pi*220*t)+np.sin(2*np.pi*233*t)))*np.minimum(1,np.minimum(t,.5-t)/.005),t0,1.)
    return b
def airhorn():
    b=buf(4.)
    for t0,l in ((0,.35),(.45,.35),(.9,1.5)):
        t=np.arange(int(l*R))/R; add(b,np.tanh(2*sum(((t*f*(1-.06*np.exp(-t*20)))%1*2-1) for f in (311,370,466)))*np.minimum(1,np.minimum(t/.01,(l-t)/.05)),t0,1.)
    return b
def firealarm():
    b=buf(4.)
    for c in range(1):
        for i in range(3): t=np.arange(int(.5*R))/R; add(b,np.tanh(3*np.sin(2*np.pi*3100*t))*np.minimum(1,np.minimum(t,.5-t)/.004),i*1.,1.)
    return b
# ---------- fun
def phonering():
    b=buf(4.); t=np.arange(int(.9*R))/R
    for t0 in (0,1.1): add(b,np.tanh(1.5*(np.sin(2*np.pi*1180*t)+np.sin(2*np.pi*1480*t))*(.55+.45*np.sign(np.sin(2*np.pi*20*t))))*np.minimum(1,(.9-t)/.03),t0,.8)
    return b
def robot():
    b=buf(3.2)
    for i in range(16): f=rng.choice([220,330,440,550,660,880,990]); t=np.arange(int(.17*R))/R; add(b,np.sin(2*np.pi*f*t+6*np.sin(2*np.pi*f*.5*t))*np.minimum(1,(.17-t)/.02),i*.2,.7)
    return b
def levelup():
    b=tune([(72,.5),(76,.5),(79,.5),(84,1),(79,.5),(84,2),(None,1),(74,.5),(77,.5),(81,.5),(86,1),(81,.5),(86,2),(None,1)],.24,ld); return b
def spaceship():
    b=buf(4.); 
    for i in range(8): t=np.arange(int(.45*R))/R; add(b,np.sin(2*np.pi*np.cumsum(500+(1500 if i%2 else 900)*(t/.45)**2)/R)*np.sin(np.pi*t/.45),i*.5,.8)
    return b
for f in (chimes,marimba,birds,beep,bell,siren,arcade,pulse,musicbox,kalimba,harp,guitar,crystal,warmpad,elise,ode,morningmood,spring,canon,jingle,ocean,rain,rooster,cuckoo,stream,dance,funk,march,dhol,twinbell,buzzer,airhorn,firealarm,phonering,robot,levelup,spaceship):
    s=f(); s=s/np.abs(s).max(); s=np.tanh(1.5*s)/np.tanh(1.5)*.92
    p=f"/tmp/{f.__name__}.wav"
    with wave.open(p,'wb') as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(R); w.writeframes((s*32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg','-y','-v','error','-i',p,'-c:a','libvorbis','-q:a','3',f"{out}/s_{f.__name__}.ogg"],check=True)
