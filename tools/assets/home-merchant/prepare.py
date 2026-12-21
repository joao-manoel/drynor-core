"""Generate the native Home Merchant source; never writes the packed cache."""
from pathlib import Path
import json

ROOT = Path('A:/dev/drynor/cache-unpacked')
LABELS = ['Melee Weapons', 'Melee Armour', 'Ranged Weapons', 'Ranged Armour', 'Magic', 'Food & Potions',
          'Skilling Tools', 'Hunter', 'Herblore', 'Construction', 'Farming']

def generate(interface, width, height, count):
    components = {i: dict(id=interface << 16 | i, type=0, parent=0, baseWidth=1, baseHeight=1, hidden=True) for i in range(count)}
    sequence = 500
    def put(i, kind, x, y, w, h, parent=0, **kw):
        components[i] = dict(id=interface << 16 | i, type=kind, parent=parent, basePositionX=x,
                             basePositionY=y, baseWidth=w, baseHeight=h, **kw)
    def add(kind, x, y, w, h, parent=0, **kw):
        nonlocal sequence
        put(sequence, kind, x, y, w, h, parent, **kw)
        sequence += 1
    def text(i, value, x, y, w, h, parent=0, font=494, colour=0xffb83f, align=0, **kw):
        properties=dict(text=value, fontId=font, colour=colour, shaded=True,
                        lineHeight=12, horizontalTextAlign=align, verticalTextAlign=1)
        properties.update(kw)
        put(i, 4, x, y, w, h, parent, **properties)
    def rect(i, x, y, w, h, parent=0, colour=0x211e18, **kw):
        put(i, 3, x, y, w, h, parent, colour=colour, filled=True, **kw)
    def sprite(i, image, x, y, w, h, parent=0, tiled=False, **kw):
        put(i, 5, x, y, w, h, parent, defaultImage=image, aBoolean4861=tiled, **kw)
    def button_skin(parent, w, h):
        for y in range(h):
            f=y/max(1,h-1)
            colour=sum(round(a+(b-a)*f)<<shift for a,b,shift in [(89,51,16),(82,47,8),(65,36,0)])
            add(3,0,y,w,1,parent,colour=colour,filled=True)
        for image,x,y,bw,bh,tiled in [(913,0,0,9,9,False),(914,w-9,0,9,9,False),(915,0,h-9,9,9,False),(916,w-9,h-9,9,9,False),
              (917,0,9,9,h-18,True),(918,9,0,w-18,9,True),(919,w-9,9,9,h-18,True),(920,9,h-9,w-18,9,True)]:
            add(5,x,y,bw,bh,parent,defaultImage=image,aBoolean4861=tiled)
    def outline(i,parent,w,h,hidden=True):
        put(i,0,0,0,w,h,parent,hidden=hidden)
        for x,y,bw,bh in [(1,1,w-2,1),(1,h-2,w-2,1),(1,2,1,h-4),(w-2,2,1,h-4)]:
            add(3,x,y,bw,bh,i,colour=0xd4cdb8,filled=True)
    put(0,0,0,0,width,height,-1,horizontalPositionMode=1 if interface==3084 else 0,verticalPositionMode=1 if interface==3084 else 0)
    put(1,0,0,0,width,height)
    add(5,4,4,width-8,height-8,1,defaultImage=297,aBoolean4861=True)
    add(5,5,5,width-10,22,1,defaultImage=1124,aBoolean4861=True)
    for image,x,y,w,h,tiled in [(820,0,-13,width,32,True),(822,0,height-20,width,32,True),(821,-13,0,32,height,True),(823,width-20,0,32,height,True),
              (824,0,0,32,32,False),(825,width-32,0,32,32,False),(826,0,height-32,32,32,False),(827,width-32,height-32,32,32,False)]:
        add(5,x,y,w,h,1,defaultImage=image,aBoolean4861=tiled)
    sprite(5,535,width-29,7,19,18,name='Close',options=['Close'],setting={'setting':2,'anInt7413':-1})
    if interface==3084:
        components[0]['onLoad']={'script':6816,'args':[0]}
        text(6,'Home Shop',115,5,260,22,font=496,align=1)
        text(16,'',336,6,112,20,align=2)
        text(17,'0',0,0,1,1,hidden=True)
        text(31,'Combat',12,31,106,16,font=495)
        text(32,'Skilling',12,173,106,16,font=495)
        backgrounds=list(range(7,16))+[18,19]
        for n,label in enumerate(LABELS):
            y=48+n*20 if n<6 else 190+(n-6)*20
            put(backgrounds[n],0,12,y,108,20)
            button_skin(backgrounds[n],108,20)
            put(20+n,0,12,y,108,20,name=label,options=['Select'],setting={'setting':2,'anInt7413':-1})
            text(35+n,label,3,0,102,20,20+n,align=1)
            outline(400+n,20+n,108,20,hidden=n!=0)
        for slot in range(42):
            x=128+slot%7*48; y=34+slot//7*43; card=100+slot*6
            rect(50+slot,x,y,46,41,colour=0x29261f,hidden=True)
            put(card,0,x,y,46,41,name='Item',options=['Info','Buy 1','Buy 5','Buy 10','Buy 50','Buy 500','Buy X'],setting={'setting':254,'anInt7413':-1},hidden=True)
            sprite(card+1,-1,5,0,36,32,card)
            text(card+2,'',2,0,43,12,card,colour=0xffff00)
            text(card+3,'',13,30,32,11,card,colour=0xffff00,align=2)
            text(card+4,'',0,0,1,1,card,hidden=True)
            sprite(card+5,13229,2,31,9,9,card)
    else:
        text(6,'Item information',9,5,145,22,font=495,align=1)
        sprite(10,-1,12,35,36,32)
        text(11,'',52,34,125,34,lineCount=3)
        rect(18,10,74,170,1,colour=0x817966)
        text(12,'Select an item to view its details.',12,83,166,117,colour=0xe6d9b7,verticalTextAlign=0,lineCount=0)
        rect(19,10,205,170,1,colour=0x817966)
        text(13,'',12,213,100,20,align=1)
        put(7,0,120,213,58,24)
        button_skin(7,58,24)
        put(15,0,120,213,58,24,name='Buy',options=['Buy'],setting={'setting':2,'anInt7413':-1})
        text(21,'Buy',0,0,58,24,15,align=1)
        text(14,'',10,240,170,16,align=1)
    destination=ROOT/'interfaces'/str(interface)
    destination.mkdir(exist_ok=True)
    for i,data in components.items():
        (destination/f'{i}.json').write_text(json.dumps(data,indent=2)+'\n')
    return len(components)

def metadata(directory, ids):
    path=ROOT/directory/'index.json'; data=json.loads(path.read_text())
    for i in ids:
        data['archives'].setdefault(str(i),{'version':1,'compression':'gzip'})
    path.write_text(json.dumps(data,indent=2)+'\n')

def catalog(kind, additions):
    path=ROOT/'gamevals'/f'{kind}.json'; data=json.loads(path.read_text())
    count=sum(str(i) not in data['entries'] for i in additions)
    data['entries'].update({str(i):value for i,value in additions.items()})
    for field in ('cache_ids','named'):
        if field in data.get('coverage',{}):data['coverage'][field]+=count
    path.write_text(json.dumps(data,indent=2)+'\n')

generate(3084,486,306,1200)
generate(3085,190,261,800)
inventory=ROOT/'interfaces'/'3086'
inventory.mkdir(exist_ok=True)
for path in (ROOT/'interfaces'/'1266').glob('*.json'):
    component=int(path.stem)
    definition=json.loads(path.read_text())
    definition['id']=(3086<<16)|component
    (inventory/path.name).write_text(json.dumps(definition,indent=2)+'\n')
metadata('interfaces',[3084,3085,3086]); metadata('clientscripts',[6816]); metadata('graphics',[13229])
catalog('interface',{3084:'drynor_home_merchant',3085:'drynor_home_merchant_info',3086:'drynor_home_merchant_inventory'})
catalog('clientscript',{6816:'[clientscript,drynor_home_merchant_refresh]'})
catalog('npc',{16001:'drynor_home_merchant'})
catalog('graphic',{13229:'drynor_home_merchant_coin'})
print('Generated Home Merchant interface source, 2008 components including native selling inventory.')
