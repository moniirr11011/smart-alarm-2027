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
for f in (chimes,marimba,birds,beep,bell,siren,arcade,pulse):
    s=f(); s=s/np.abs(s).max(); s=np.tanh(1.5*s)/np.tanh(1.5)*.92
    p=f"/tmp/{f.__name__}.wav"
    with wave.open(p,'wb') as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(R); w.writeframes((s*32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg','-y','-v','error','-i',p,'-c:a','libvorbis','-q:a','4',f"{out}/s_{f.__name__}.ogg"],check=True)
