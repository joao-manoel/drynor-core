"""Generate the native teleport manager source; never writes the packed cache."""
from pathlib import Path
import json

ROOT=Path('A:/dev/drynor/cache-unpacked')
ID=3073
MAX_ROWS=220
DEST=ROOT/'interfaces'/str(ID)
DEST.mkdir(exist_ok=True)
C={i:dict(id=ID<<16|i,type=0,parent=0,baseWidth=1,baseHeight=1,hidden=True) for i in range(4000)}
seq=3500
def put(i,t,x,y,w,h,p=0,**kw):
 C[i]=dict(id=ID<<16|i,type=t,parent=p,basePositionX=x,basePositionY=y,baseWidth=w,baseHeight=h,**kw)
def add(t,x,y,w,h,p=0,**kw):
 global seq
 put(seq,t,x,y,w,h,p,**kw);seq+=1
def text(i,s,x,y,w,h,p=0,font=495,col=0xd9a34e,align=0,**kw):
 put(i,4,x,y,w,h,p,text=s,fontId=font,colour=col,shaded=True,lineHeight=14,horizontalTextAlign=align,verticalTextAlign=1,lineCount=1,**kw)
def rect(i,x,y,w,h,p=0,col=0x25221c,filled=True,**kw):put(i,3,x,y,w,h,p,colour=col,filled=filled,**kw)
def click(i,s,x,y,w,h,p=0):put(i,0,x,y,w,h,p,name=s,options=[s],setting={'setting':2,'anInt7413':-1})
def image(i,g,x,y,w,h,p=0,tile=False,**kw):put(i,5,x,y,w,h,p,defaultImage=g,aBoolean4861=tile,**kw)

# Reference proportions, laid out individually in native logical pixels.
W,H=486,306
put(0,0,0,0,W,H,-1,horizontalPositionMode=1,verticalPositionMode=1,onLoad={'script':6812,'args':[2]})
put(1,0,0,0,W,H)
add(3,0,0,W,H,1,colour=0x494438,filled=True)
add(5,5,5,W-10,22,1,defaultImage=1124,aBoolean4861=True)
for g,x,y,w,h,t in [(820,0,-13,W,32,True),(822,0,H-20,W,32,True),(821,-13,0,32,H,True),(823,W-20,0,32,H,True),(824,0,0,32,32,False),(825,W-32,0,32,32,False),(826,0,H-32,32,32,False),(827,W-32,H-32,32,32,False)]:add(5,x,y,w,h,1,defaultImage=g,aBoolean4861=t)

def inset_outline(i,w,h,p,col,hidden=False):
 # A container holding filled strips avoids toolkit outline clipping at its bounds.
 put(i,0,0,0,w,h,p,hidden=hidden)
 for x,y,bw,bh in [(1,1,w-2,1),(1,h-2,w-2,1),(1,2,1,h-4),(w-2,2,1,h-4)]:add(3,x,y,bw,bh,i,colour=col,filled=True)

def bevel(x,y,w,h,p=0,light=0x817966,dark=0x211e18):
 for xx,yy,bw,bh,col in [(x,y,w,1,light),(x,y,1,h,light),(x,y+h-1,w,1,dark),(x+w-1,y,1,h,dark)]:add(3,xx,yy,bw,bh,p,colour=col,filled=True)

# Compact layout constrained to the native CENTRAL viewport (512 x 334).
rect(2,10,34,136,262,col=0x3e392f);rect(3,10,34,135,261,col=0x211e18,filled=False)
rect(4,152,34,324,262,col=0x494438);rect(5,152,34,323,261,col=0x211e18,filled=False)
bevel(11,35,134,260,light=0x6b6453);bevel(153,35,322,260,light=0x6b6453)
rect(113,12,36,131,21,col=0x817966,filled=False);bevel(12,36,132,22)
rect(114,154,36,319,21,col=0x817966,filled=False);bevel(154,36,320,22)
image(6,535,W-29,7,19,18,name='Close',options=['Close'],setting={'setting':2,'anInt7413':-1})
text(7,'Teleport Manager',60,5,W-120,22,font=496,col=0xf0b85a,align=1)
text(8,'Categories',16,36,124,22,font=496,col=0xe5dfd2,align=1)
text(9,'Favourites',158,36,124,22,font=496,col=0xe5dfd2)
click(10,'Search',286,38,182,18)
rect(11,1,1,180,16,10,col=0x332f26)
rect(12,6,4,1,10,10,col=0xe5dfd2,hidden=True)
rect(13,2,2,177,13,10,col=0xa2987c,filled=False,hidden=True)
C[10].update(onClick={'script':6813,'args':[1,1]},onMouseOver={'script':69,'args':[0,ID<<16|13]},onMouseLeaveScript={'script':69,'args':[1,ID<<16|13]})
text(14,'Search...',6,0,170,18,10,font=494,col=0x827c6d)
rect(15,1,1,179,15,10,col=0x817966,filled=False)
text(16,'',0,0,1,1,hidden=True);text(17,'Favourites',0,0,1,1,hidden=True)
text(18,'0',0,0,1,1,hidden=True)
text(19,'Click a star to add a favourite.',6,8,286,34,40,font=494,col=0xb4ac9d,align=1)

click(20,'Teleport again',356,269,112,24)
text(21,'<col=bc8055>Last:</col> None',158,269,190,24,font=494,col=0xe5dfd2)
text(2499,'Teleport again',3,1,106,22,20,font=496,col=0xf0b85a,align=1)
put(23,0,0,0,112,24,20)
for row in range(24):
 f=row/23;c=sum(round(a+(b-a)*f)<<shift for a,b,shift in [(105,64,16),(96,56,8),(75,40,0)])
 add(3,0,row,112,1,23,colour=c,filled=True)
for g,x,y,w,h,t in [(1259,0,0,9,9,False),(1260,103,0,9,9,False),(1261,0,15,9,9,False),(1262,103,15,9,9,False),(1263,0,9,9,6,True),(1264,9,0,94,9,True),(1265,103,9,9,6,True),(1266,9,15,94,9,True)]:add(5,x,y,w,h,23,defaultImage=g,aBoolean4861=t)
inset_outline(25,112,24,20,0xb9ac8e,hidden=True)
inset_outline(26,108,20,20,0x211e18,hidden=True)
C[26].update(basePositionX=2,basePositionY=2)
C[20].update(onMouseOver={'script':69,'args':[0,ID<<16|25]},onMouseLeaveScript={'script':69,'args':[1,ID<<16|25]},onHold={'script':69,'args':[0,ID<<16|26]},onRelease={'script':69,'args':[1,ID<<16|26]})
rect(24,154,264,320,1,col=0x211e18)
put(40,0,156,62,300,198,scrollWidth=300,scrollHeight=198)
rect(116,457,61,17,199,col=0x211e18,filled=False);bevel(457,61,18,200,light=0x817966)
put(41,0,458,62,16,198)
labels=['Favourites','Training','Slaying','Bossing','Skilling','Wilderness','Minigames','Cities']
icons=list(range(13220,13228))
for i,(label,icon) in enumerate(zip(labels,icons)):
 y=61+i*27+(3 if i>0 else 0)
 click(50+i,label,12,y,132,24)
 rect(65+i,0,0,132,24,50+i,col=0x454035)
 bevel(0,0,132,24,50+i,light=0x817966,dark=0x211e18)
 text(75+i,label,31,0,88,24,50+i,font=495,col=0xd9a34e)
 image(85+i,icon,5,2,20,20,50+i)
 inset_outline(95+i,132,24,50+i,0xd4cdb8,hidden=i!=0)
 inset_outline(104+i,128,20,50+i,0xa79c82,hidden=True)
 C[104+i].update(basePositionX=2,basePositionY=2)
 C[50+i].update(onMouseOver={'script':69,'args':[0,ID<<16|104+i]},onMouseLeaveScript={'script':69,'args':[1,ID<<16|104+i]})
text(103,'0',112,0,16,24,50,font=494,col=0xbfb6a4,align=2)
rect(112,16,87,124,1,col=0x817966)
for i in range(MAX_ROWS):
 b=200+i*10;y=i*22
 click(b,'Teleport',0,y,300,21,40)
 rect(b+1,0,0,300,21,b,col=0x302c23)
 rect(b+2,1,1,297,18,b,col=0x211e18,filled=False)
 text(b+3,'',6,0,266,21,b,font=495,col=0xd9a34e)
 click(b+4,'Toggle favourite',274,0,24,21,b)
 image(b+5,13228,3,1,18,18,b+4)
 text(b+6,'',152,0,120,21,b,font=494,col=0xff4343,align=2)
 rect(b+7,2,2,295,16,b,col=0x817966,filled=False,hidden=True)
 text(b+8,'',0,0,1,1,b,hidden=True);text(b+9,'0',0,0,1,1,b,hidden=True)
 image(3000+i,13225,230,5,11,11,b,hidden=True)
 C[b].update(hidden=True,onMouseOver={'script':69,'args':[0,ID<<16|b+7]},onMouseLeaveScript={'script':69,'args':[1,ID<<16|b+7]})
for component in [6,20]+list(range(50,58))+[200+i*10+offset for i in range(MAX_ROWS) for offset in [0,4]]:
 C[component]['onClick']={'script':6813,'args':[0,1]}
assert seq < 4000, seq
for i,d in C.items():(DEST/f'{i}.json').write_text(json.dumps(d,indent=2)+'\n')

def add_metadata(folder,ids):
 p=ROOT/folder/'index.json';s=p.read_text();j=json.loads(s)
 for i in ids:
  if str(i) not in j['archives']:s=s.replace('"archives": {','"archives": {\n    "'+str(i)+'": {"version": 1, "compression": "gzip"},',1)
 p.write_text(s)
def gamevals(kind,entries):
 p=ROOT/'gamevals'/f'{kind}.json';j=json.loads(p.read_text());count=0
 for k,v in entries.items():
  if str(k) not in j['entries']:count+=1
  j['entries'][str(k)]=v
 coverage=j.get('coverage',j)
 delta=len(j['entries'])-coverage.get('cache_ids',len(j['entries']))
 if 'cache_ids' in coverage:coverage['cache_ids']=len(j['entries'])
 if 'named' in coverage:coverage['named']+=delta
 p.write_text(json.dumps(j,indent=2)+'\n')
add_metadata('interfaces',[ID]);add_metadata('clientscripts',[6810,6811,6812,6813,6814]);add_metadata('graphics',list(range(13220,13229)))
gamevals('interface',{ID:'drynor_teleport_manager'})
gamevals('clientscript',{6810:'[proc,drynor_teleport_layout]',6811:'[clientscript,drynor_teleport_key]',6812:'[clientscript,drynor_teleport_refresh]',6813:'[clientscript,drynor_teleport_search_focus]',6814:'[clientscript,drynor_teleport_search_caret]'})
gamevals('graphic',{13220+i:'drynor_teleport_refined_'+name for i,name in enumerate(['favourites','training','slaying','bossing','skilling','wilderness','minigames','cities','star_gray'])})
print('Generated',len(C),'native components; 3073; scripts 6810..6814')









