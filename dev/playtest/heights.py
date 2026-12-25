import sys, zlib, struct, glob, gzip, os
def nbt(b):
    p=0
    def rd(f):
        nonlocal p
        v=struct.unpack_from('>'+f,b,p); p+=struct.calcsize(f); return v[0]
    def s():
        nonlocal p
        n=rd('H'); v=b[p:p+n].decode('utf-8','replace'); p+=n; return v
    def val(t):
        nonlocal p
        if t==1: return rd('b')
        if t==2: return rd('h')
        if t==3: return rd('i')
        if t==4: return rd('q')
        if t==5: return rd('f')
        if t==6: return rd('d')
        if t==7: n=rd('i'); p+=n; return None
        if t==8: return s()
        if t==9:
            et=rd('b'); n=rd('i'); return [val(et) for _ in range(n)]
        if t==10:
            o={}
            while True:
                et=rd('b')
                if et==0: return o
                k=s(); o[k]=val(et)
        if t==11: n=rd('i'); p+=4*n; return None
        if t==12:
            n=rd('i'); v=struct.unpack_from('>%dQ'%n,b,p); p+=8*n; return v
    t=rd('b'); s(); return val(t)
H={}
for f in glob.glob(sys.argv[1]+'/*.mca'):
    rx,rz=map(int,os.path.basename(f).split('.')[1:3])
    d=open(f,'rb').read()
    if len(d)<8192: continue
    for i in range(1024):
        off=int.from_bytes(d[i*4:i*4+3],'big')*4096
        if not off: continue
        n=int.from_bytes(d[off:off+4],'big'); c=d[off+4]
        if c!=2: continue
        root=nbt(zlib.decompress(d[off+5:off+4+n]))
        hm=root.get('Heightmaps',{}).get('MOTION_BLOCKING_NO_LEAVES')
        if not hm or 'full' not in root.get('Status',''): continue
        cx=rx*32+i%32; cz=rz*32+i//32
        for k in range(256):
            v=(hm[k//7]>>(9*(k%7)))&511
            H[(cx*16+k%16, cz*16+k//16)]=v-64
print(len(H)//256,'full chunks')
def best(x0,z0,r=200):
    out=[]
    for (x,z),h in H.items():
        if abs(x-x0)>r or abs(z-z0)>r or x%3 or z%3: continue
        for yaw,(dx,dz) in {0:(0,1),90:(-1,0),180:(0,-1),-90:(1,0)}.items():
            a=[H.get((x+dx*k,z+dz*k)) for k in (-3,0,1,3,6,12,24)]
            if None in a: continue
            back,here,n1,n3,n6,n12,n24=a
            if abs(back-here)>1 or n1>here-1: continue
            drop=here-max(n6,n12)
            out.append((drop,here,x,z,yaw,here-n24))
    out.sort(reverse=True)
    return out
for name,(x,z) in {'windswept':(922,-926),'jagged':(1850,1186),'meadow':(58,482),'spawn':(0,0)}.items():
    b=best(x,z)
    print(name,'(drop6-12, y, x, z, yaw, drop24)',b[:5])
    tw=[c for c in b if 18<=c[0]<=24]
    print(name,'~20',tw[:5])

import hashlib, math
M=(1<<64)-1
seed=int.from_bytes(hashlib.sha256(struct.pack('<q',4242^0x57494E47)).digest()[:8],'little')
def part(k):
    z=(seed+k*0x9E3779B97F4A7C15)&M
    z=((z^(z>>30))*0xBF58476D1CE4E5B9)&M
    z=((z^(z>>27))*0x94D049BB133111EB)&M
    return ((z^(z>>31))>>11)*2**-53
def wind(t):
    a=part(1)*2*math.pi+2*math.sin(t*2*math.pi/168000+part(2)*2*math.pi)+0.5*math.sin(t*2*math.pi/60000+part(3)*2*math.pi)
    s=3+6*(0.55+0.3*math.sin(t*2*math.pi/31000+part(4)*2*math.pi)+0.15*math.sin(t*2*math.pi/7300+part(5)*2*math.pi))
    return math.cos(a),math.sin(a),s
for t in (200,2000,6000): print('wind',t,['%.2f'%v for v in wind(t)])
def sm(v): v=min(max(v,0),1); return v*v*(3-2*v)
def ridge(x,y,z,t):
    wx,wz,s=wind(t); here=H.get((math.floor(x),math.floor(z)))
    if here is None: return 0
    top=here; sum_=w=0
    for sp in (-20,-10,0,10,20):
        h=H.get((math.floor(x+wx*sp),math.floor(z+wz*sp)),here)
        top=max(top,h); sum_+=sp*(h-here); w+=sp*sp
    sl=sum_/w
    if sl<=0: return 0
    return 4*min(max(s/6,.5),1)*sm((sl-.07)/.68)*(1-sm((y-top)/24))
for name,(cx,cz) in {'meadow':(58,482),'windswept':(975,-969),'spawn':(0,0)}.items():
    L=sorted(((ridge(x,H[(x,z)]+12,z,1500),x,H[(x,z)],z) for (x,z) in H if abs(x-cx)<80 and abs(z-cz)<80 and x%4==0 and z%4==0),reverse=True)
    print(name,'ridge lift spots',[('%.1f'%a,b,c,e) for a,b,c,e in L[:4]], 'share of columns with lift>1.6: %.2f'%(sum(1 for r in L if r[0]>1.6)/len(L)))
