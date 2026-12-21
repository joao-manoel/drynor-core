import json,pathlib,re
root=pathlib.Path('A:/dev/drynor'); refs=pathlib.Path('C:/Users/netoc/OneDrive/Desktop/inter shop')
defs={}; byname={}
import subprocess,io,zipfile
z=zipfile.ZipFile(io.BytesIO(subprocess.check_output(["git","archive","--format=zip","HEAD","--","config_obj"],cwd=root/"cache-unpacked")))
for name in z.namelist():
 if not name.endswith(".json") or name.endswith("index.json"):continue
 d=json.loads(z.read(name));defs[int(pathlib.PurePosixPath(name).stem)]=d;byname.setdefault(d.get("name","").lower(),[]).append(d)
rows=[('melee weapons','Melee Weapons','Combat',[32,112,400,768,1040,2560,25000,100000,80,280,1000,1920,2600,6400,64000,17000,100000,200000,50000]),('melee armour','Melee Armour','Combat',[928,1223,687,1007,2224,2280,8220,9871,20000,7634,7671,19000,22000,133000,138000,25000,25000,12000,78000,78000,3525,2025,20,15000,21000]),('ranged weapons','Ranged Weapons','Combat',[50,100,200,400,800,1600,2560,7,20,46,76,172,510,396,297,360,855,767,16000,3,14,43,68,141,325,56]),('ranged armour','Ranged Armour','Combat',[200,21,20,18,6,7800,3900,2500,9360,4320,3000,11000,5180,3600,78000,5000]),('magic','Magic','Combat',[10,10,10,10,4,112,225,350,5,50,76,300,252,300,2,15,2,153000,167000,297000,78000,20,900,15,1500,1500,1500,1500,7000,15000,15000,15000,15000]),('food & potions','Food & Potions','Combat',[39,65,120,560,1200,880,288]),('skilling tools','Skilling Tools','Skilling',[20,40,5,20,5,45,20,15000,918,8,14,3,4,125,48,1,16,14,25,1,1222,9044,13000,204000,981,22000,18,828,1,253,1235,20,511,80,1271]),('hunter','Hunter','Skilling',[253,1235,2459,2459,442,442,837,1994,720]),('herblore','Herblore','Skilling',[250,500,4,12,1366,649,769,270,745,543,340,520,823]),('construction','Construction','Skilling',[13,13,7,33,52,948,325000,118,167,130000,975000]),('farming','Farming','Skilling',[6,6,5,3,12,8,801,1,1,20,2,1,50,1,50,40,200,8])]
aliases={'dragon logsword':'dragon longsword','wizard rube':'wizard robe','dark magic robes set':'mystic robes set (dark)','light mystic robe set':'mystic robes set (light)','mystic robes set':'mystic robes set (blue)','pros\'yte harness m':'proselyte harness m','pros\'yte harness f':'proselyte harness f','initiate harness m':'initiate harness m','mith crossbow':'mithril crossbow','runite bolts':'rune bolts','fishig bait':'fishing bait','pestle and morter':'pestle and mortar',"red spider' egges":"red spiders' eggs",'empty sack':'empty sack','plant pot':'plant pot'}
aliases.update({"pros'yte harness m":"pros'yte harness m","pros'yte harness f":"pros'yte harness f","mith crossbow":"mith crossbow","runite bolts":"runite bolts","wizard rube":"wizard robe top","blue skirt":"wizard robe skirt","mystic robes set":"mystic robes set","light mystic robe set":"light mystic robes set","dark magic robes set":"dark mystic robes set"})
out=[]; errors=[]
for key,label,group,prices in rows:
 folder='combat' if group=='Combat' else 'skilling'
 lines=[s.strip().lower() for s in (refs/folder/(key+'.txt')).read_text().splitlines() if s.strip()]
 if key=='herblore':lines=[v for s in lines for v in (['vial of water pack','pestle and mortar'] if s=='vial of water packpestle and morter' else [s])]
 # Armour print includes helmet/boot/jewellery rows in the listed order.
 if key=='melee armour':prices=[928,1223,687,1007,2224,2280,8220,9871,20000,7634,7671,19000,22000,133000,138000,25000,25000,12000,78000,78000,3525,20,21000]
 items=[]
 for i,s in enumerate(lines):
  noted='(noted)' in s or s=='eye of newt (noted)'; name=aliases.get(s,s).replace('(noted)','').strip(); name=re.sub(r'\s+',' ',name)
  candidates=byname.get(name,[])
  if not candidates:errors.append((key,s,name));continue
  d=min((d for d in candidates if d.get('notedTemplateId',-1)==-1),key=lambda d:d['id']); iid=d['id']
  if key=='magic' and s=='wizard hat':iid=579;d=defs[iid]
  if s=='tinderbox':iid=590;d=defs[iid]
  if key=='farming' and s=='plant pot' and i==8:iid=5354
  if noted:
   matches=[v for v in defs.values() if v.get('noteId',-1)==iid and v.get('notedTemplateId',-1)!=-1]
   if matches:iid=matches[0]['id']
   else:errors.append(('note',s,iid))
  stock=1000
  if key=='construction':stock=1000000000
  if key=='ranged weapons' and ('arrow' in s or 'bolt' in s or 'knife' in s):stock=1000000000
  if key=='food & potions':stock=1000 if i==0 else 100 if i==1 else 10
  if key=='magic' and i<14:stock=1000000000
  if key=='magic' and i==28:stock=25
  if key=='farming' and i==15:stock=15
  if key=='farming' and i==16:stock=5
  if key=='farming' and i==17:stock=300
  items.append(dict(id=iid,name=d.get('name',name),price=prices[i],stock=stock))
 out.append(dict(key=key.replace(' & ','-').replace(' ','-'),label=label,group=group,items=items))
print('ERRORS',errors)
dest=root/'drynor-world-server/data/home-merchant/catalog.json';dest.parent.mkdir(exist_ok=True);dest.write_text(json.dumps(dict(displayName='Home Shop',categories=out),indent=2)+'\n');print('items',sum(len(r['items']) for r in out))

