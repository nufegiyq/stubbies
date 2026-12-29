# Stubby creepers: turns models/ into one Java pack, one Bedrock pack and rig.txt (the bones the plugin needs). No game textures: everything in models/ was painted for this.
import os,json,shutil,struct,zipfile,zlib
from PIL import Image
os.chdir(os.path.dirname(os.path.abspath(__file__)))
def png(px,path):
    raw=b''.join(b'\0'+b''.join(bytes(p) for p in r) for r in px); ch=lambda t,d: struct.pack('>I',len(d))+t+d+struct.pack('>I',zlib.crc32(t+d))
    open(path,'wb').write(b'\x89PNG\r\n\x1a\n'+ch(b'IHDR',struct.pack('>IIBBBBB',len(px[0]),len(px),8,6,0,0,0))+ch(b'IDAT',zlib.compress(raw,9))+ch(b'IEND',b''))
NS='stubbies'; n4=lambda q: round(q,4)+0
PLAIN=('green','yellow','orange','blue'); COLORS=PLAIN+('plains','forest','birch','dark_forest','pale_garden','cherry','taiga','jungle','swamp','savanna','desert','badlands','snowy','ocean','lush_caves','dripstone')
# bone, parent, pivot, drawn part. Resting place, sixteenths of a block, front is -z, right is +x.
BONES=[('root',None,(0,0,0),None),('tip','root',(0,0,0),None),('body','tip',(0,4,0),'body'),('head','body',(0,12,0),'head')]+[(f'leg_{q}{i}','tip',(x,4,z),'leg') for q,x in(('r',2),('l',-2)) for i,z in enumerate((-3.1,3.1))]
def pale(q): return tuple(round(v+(255-v)*.5) for v in q[:3])+(255,) if q[3] else (0,0,0,0) # the flash before the bang
if __name__=='__main__':
    def w(p,o): os.makedirs(os.path.dirname(p),exist_ok=True); json.dump(o,open(p,'w'),indent=1)
    for d in('jpack','bpack'): shutil.rmtree(d,ignore_errors=True)
    A=f'jpack/assets/{NS}'; os.makedirs(A+'/textures/item'); os.makedirs('bpack/textures/entity')
    w('jpack/pack.mcmeta',{"pack":{"description":"Stubby creepers","min_format":97,"max_format":97}}); TINT=[{"type":"minecraft:custom_model_data","index":0,"default":16777215}]
    LOOKS=json.load(open('models/looks.json')); PAINT=Image.open('models/paint.png').convert('RGBA') # paint.png: five looks to a row, in the order of COLORS
    for k,name in enumerate(COLORS):
        P=LOOKS[name]; im=PAINT.crop((k%5*128,k//5*128,(k%5+1)*128,(k//5+1)*128)); solid=[[im.getpixel((x,y)) for x in range(im.width)] for y in range(im.height)]; lit=[[pale(q) for q in r] for r in solid]
        for t,px in((name,solid),(name+'_flash',lit)): png(px,f'{A}/textures/item/{t}.png'); png(px,f'bpack/textures/entity/stubby_{t}.png')
        geo=[]; done=set()
        for n,par,pv,part in BONES:
            els=[]; cubes=[]
            for c in (P[part] if part else ()):
                f=dict(c['paint']); u1,v1,u2,v2=f['down']; f['down']=(u1,v2,u2,v1); o,s,i=c['at'],c['size'],c['grow']
                els.append({"from":[n4(8+o[j]-i) for j in range(3)],"to":[n4(8+o[j]+s[j]+i) for j in range(3)],"faces":{q:{"uv":[t/8 for t in a],"texture":"#skin","tintindex":0} for q,a in f.items()}})
                q={"origin":[n4(-(o[0]+pv[0]+s[0])),n4(o[1]+pv[1]),n4(o[2]+pv[2])],"size":list(s),"uv":{q:({"uv":[a[2],a[3]],"uv_size":[a[0]-a[2],a[1]-a[3]]} if q in('up','down') else {"uv":[a[0],a[1]],"uv_size":[a[2]-a[0],a[3]-a[1]]}) for q,a in f.items()}}
                if i: q["inflate"]=i
                cubes.append(q)
            if part and part not in done:
                done.add(part); assert all(-16<=q<=32 for e in els for q in e['from']+e['to'])
                for t in('','_flash'):
                    m={"textures":{"skin":f"{NS}:item/{name}{t}","particle":f"{NS}:item/{name}{t}"},"elements":els} if not t else {"parent":f"{NS}:item/{name}_{part}","textures":{"skin":f"{NS}:item/{name}_flash"}}
                    w(f'{A}/models/item/{name}_{part}{t}.json',m); w(f'{A}/items/{name}_{part}{t}.json',{"model":{"type":"minecraft:model","model":f"{NS}:item/{name}_{part}{t}","tints":TINT}})
            g={"name":n,"pivot":[-pv[0]+0,pv[1],pv[2]]}
            if par: g["parent"]=par
            if cubes: g["cubes"]=cubes
            geo.append(g)
        w(f'bpack/models/entity/{name}.geo.json',{"format_version":"1.12.0","minecraft:geometry":[{"description":{"identifier":f"geometry.stubby.{name}","texture_width":128,"texture_height":128,"visible_bounds_width":3,"visible_bounds_height":3,"visible_bounds_offset":[0,1,0]},"bones":geo}]})
    MIDS=[]
    for q in('head','body','leg'):
        E=json.load(open(f'{A}/models/item/green_{q}.json'))['elements']; lo=[min(e['from'][i] for e in E) for i in range(3)]; hi=[max(e['to'][i] for e in E) for i in range(3)]; m=[(x+y)/2-8 for x,y in zip(lo,hi)]
        MIDS.append(' '.join(map(str,['mid',q]+[n4(v/16) for v in(-m[0],m[1],-m[2])]+[n4((y-x)/32) for x,y in zip(lo,hi)])))
    open('rig.txt','w').write('\n'.join(['look '+c for c in COLORS]+[' '.join(map(str,['bone',n,p or '-',*pv,part or '-'])) for n,p,pv,part in BONES]+MIDS)+'\n') # MIDS: each piece's middle (turned the way the game shows items) and half its size, for the bang
    open('looks.txt','w').write('\n'.join(COLORS)+'\n'); import bedrock; bedrock.write(w,COLORS)
    shutil.copy(f'{A}/textures/item/green.png','jpack/pack.png'); shutil.copy('jpack/pack.png','bpack/pack_icon.png')
    def pack(d,out): # fixed dates, so the same model always gives the same file
        with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED) as z:
            for r,ds,fs in os.walk(d):
                ds.sort()
                for f in sorted(fs): i=zipfile.ZipInfo(os.path.relpath(os.path.join(r,f),d),(2026,1,1,0,0,0)); i.compress_type=zipfile.ZIP_DEFLATED; z.writestr(i,open(os.path.join(r,f),'rb').read())
    pack('jpack',f'{NS}-java.zip'); pack('bpack',f'{NS}.mcpack'); print(len(COLORS),'colors; java',os.path.getsize(f'{NS}-java.zip'),'bedrock',os.path.getsize(f'{NS}.mcpack'))
