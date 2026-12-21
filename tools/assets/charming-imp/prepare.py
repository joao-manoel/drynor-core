"""Generate native settings and the sixth Reaper card; never writes packed cache."""
import json
from pathlib import Path

ROOT = Path('A:/dev/drynor/cache-unpacked')
ID = 3087
folder = ROOT / 'interfaces' / str(ID)
folder.mkdir(exist_ok=True)
c = {i: dict(id=ID << 16 | i, type=0, parent=0, baseWidth=1, baseHeight=1, hidden=True) for i in range(256)}
seq = 180

def put(i, kind, x, y, w, h, parent=0, **kw):
    c[i] = dict(id=ID << 16 | i, type=kind, parent=parent, basePositionX=x, basePositionY=y,
                baseWidth=w, baseHeight=h, **kw)

def add(kind, x, y, w, h, parent=1, **kw):
    global seq
    put(seq, kind, x, y, w, h, parent, **kw)
    seq += 1

def text(i, value, x, y, w, h, parent=0, font=494, colour=0xcfc7b3, align=0):
    put(i, 4, x, y, w, h, parent, text=value, fontId=font, colour=colour, shaded=True,
        lineHeight=12, horizontalTextAlign=align, verticalTextAlign=1)

action = dict(options=['Toggle'], setting={'setting': 2, 'anInt7413': -1})
put(0, 0, 0, 0, 486, 306, -1, horizontalPositionMode=1, verticalPositionMode=1)
put(1, 0, 0, 0, 486, 306)
add(5, 4, 4, 478, 298, defaultImage=297, aBoolean4861=True)
add(5, 5, 5, 476, 22, defaultImage=1124, aBoolean4861=True)
for image,x,y,w,h,tile in [(820,0,-13,486,32,True),(822,0,286,486,32,True),
    (821,-13,0,32,306,True),(823,466,0,32,306,True),(824,0,0,32,32,False),
    (825,454,0,32,32,False),(826,0,274,32,32,False),(827,454,274,32,32,False)]:
    add(5,x,y,w,h,defaultImage=image,aBoolean4861=tile)
put(5,5,460,7,18,18,defaultImage=535,name='Close',options=['Close'],setting={'setting':2,'anInt7413':-1})
text(6,'Charming Imp Settings',35,5,410,22,font=496,colour=0xffb83f,align=1)
add(3,10,34,466,44,colour=0x211e18,filled=True)
add(3,10,34,466,44,colour=0x81745b,filled=False)
text(12,'Selected charms are destroyed for Summoning experience. Unchecked charms are sent directly to your backpack.',18,36,450,40,align=1)
text(10,'Primary charms',12,81,240,19,font=495,colour=0xffb83f)
text(11,'Secondary charms',12,210,240,19,font=495,colour=0xffb83f)
for i,y in [(20,84),(21,213)]:
    put(i,5,454,y,14,14,defaultImage=3303,name='Toggle all charms in this group',**action)
    text(i+2,'Toggle all:',382,y-2,66,18)
names=[('Gold',4),('Green',8),('Crimson',12),('Blue',16),('Obsidian',6),('Abyssal',6),('Talon beast',6)]
for index,(name,xp) in enumerate(names):
    base=100+index*6
    col=index%3 if index<4 else (index-4)%3
    x=12+154*col
    y=103+54*(index//3) if index<4 else 232
    add(3,x,y,149,49,colour=0x352f26,filled=True)
    add(3,x,y,149,49,colour=0x756b56,filled=False)
    put(base,0,x,y,149,49,name=name+' charm',**action)
    text(base+1,name,5,2,121,20,base)
    put(base+2,5,5,26,16,16,base,defaultImage=13230,aBoolean4861=False)
    text(base+3,str(xp)+' xp',27,25,111,17,base)
    put(base+4,5,130,5,14,14,base,defaultImage=3303,name='Destroy '+name+' charms for XP',**action)
text(13,'XP shown is base XP. Your normal Summoning XP rate applies.',12,283,462,15,colour=0xaaa18b,align=1)
assert seq<256
for i,d in c.items(): (folder/f'{i}.json').write_text(json.dumps(d,indent=2)+'\n',encoding='utf-8')
path=ROOT/'interfaces/index.json'; data=json.loads(path.read_text(encoding='utf-8'))
data['archives'].setdefault(str(ID),dict(version=1,compression='gzip'))
path.write_text(json.dumps(data,indent=2)+'\n',encoding='utf-8')
path=ROOT/'gamevals/interface.json';data=json.loads(path.read_text(encoding='utf-8'))
if str(ID) not in data['entries']:
    for field in ('cache_ids','named'):data['coverage'][field]+=1
data['entries'][str(ID)]='drynor_charming_imp_settings'
path.write_text(json.dumps(data,indent=2)+'\n',encoding='utf-8')
path=ROOT/'graphics/index.json';data=json.loads(path.read_text(encoding='utf-8'))
data['archives'].setdefault('13230',dict(version=1,compression='gzip'))
path.write_text(json.dumps(data,indent=2)+'\n',encoding='utf-8')
path=ROOT/'gamevals/graphic.json';data=json.loads(path.read_text(encoding='utf-8'))
if '13230' not in data['entries']:
    for field in ('cache_ids','named'):data['coverage'][field]+=1
data['entries']['13230']='drynor_experience_icon'
path.write_text(json.dumps(data,indent=2)+'\n',encoding='utf-8')

item=ROOT/'config_obj/25350.json'; data=json.loads(item.read_text(encoding='utf-8'))
assert data['name']=='Charming imp' and data['options'][2]=='Configure'
data['options'][3]=None
item.write_text(json.dumps(data,indent=2)+'\n',encoding='utf-8')

# Reserved sixth card: retain every old component ID and native button geometry.
reaper=ROOT/'interfaces/3083'
for i in range(10):
    d=json.loads((reaper/f'{60+i}.json').read_text(encoding='utf-8'))
    d['id']=(3083<<16)|(70+i)
    if 60<=d.get('parent',-1)<=69:d['parent']+=10
    if i==0:d['basePositionX']+=232
    if i==2:d['text']='Charming imp'
    if i==3:d['text']='Collects charms, or destroys selected charms for Summoning XP.'
    if i==5:d['name']='Buy Charming imp'
    if i==7:d['text']='100'
    (reaper/f'{70+i}.json').write_text(json.dumps(d,indent=2)+'\n',encoding='utf-8')
for n,old in enumerate([150,151,*range(152,160)]):
    d=json.loads((reaper/f'{old}.json').read_text(encoding='utf-8'));d['id']=(3083<<16)|(160+n)
    if d.get('parent')==64:d['parent']=74
    if old in (150,151):d['basePositionX']+=232
    (reaper/f'{160+n}.json').write_text(json.dumps(d,indent=2)+'\n',encoding='utf-8')
print('Generated settings256 components, Reaper170 components, item Configure kept in slot3; packed cache unchanged.')
