"""Reference-menu destinations. Existing Drynor destinations override matching entries."""
from pathlib import Path
import json,re
rows=[]
def add(category,label,x,y,plane=0,**rules):
 key=re.sub(r'[^a-z0-9]+','-',label.lower()).strip('-')
 rows.append(dict(id=key,label=label,categories=category.split(','),x=x,y=y,plane=plane,**rules))

for label,x,y in [
 ('Chickens',3235,3293),('Goblins',3245,3243),('Cows',3257,3267),('Wolves',2856,3496),
 ('Stronghold of Security: Minotaurs',1860,5244),('Stronghold of Security: Flesh Crawlers',2042,5189),
 ('Rock Crabs',2675,3712),('Hill Giants',3116,9850),('Moss Giants (Varrock Sewers)',3165,9878),
 ('Fire Giants',2577,9883),('Waterfiends',1762,5336)]:add('Training',label,x,y)
add('Training','Yaks',2323,3794,quests=['FREMENNIK_ISLES'])
add('Training','Experiments',3557,9948,started=['CREATURE_OF_FENKENSTRAIN'])
add('Training,Cities','Desert Bandit Camp',3176,2987,aliases=['Bandits'])
add('Training','Monkey Skeletons',2805,9142,quests=['MONKEY_MADNESS'])
add('Training','Magic Guild (66 Magic)',2591,3088,levels={'MAGIC':66})
add('Training','Ranging Guild (40 Ranged)',2657,3439,levels={'RANGE':40})
add('Training,Minigames',"Warriors' Guild",2879,3542,special='warriors',aliases=["Warriors' Guild (130 Attack & Strength)"])

for label,x,y,plane,rules in [
 ('Ancient Cave',1764,5365,1,{'special':'ancient-cavern'}),
 ('Asgarnian Ice Dungeon',3008,9550,0,{}),('Brimhaven Dungeon',2745,3152,0,{}),
 ('Brine Rat Cavern',2696,10121,0,{'quests':['OLAFS_QUEST']}),('Chaos Tunnels',3183,5471,0,{}),
 ('Edgeville Dungeon',3097,9868,0,{}),('Fremennik Dungeon',2808,10002,0,{}),
 ('Frost Dragon Entrance',3033,9599,0,{'levels':{'DUNGEONEERING':85}}),
 ('Jadinko Lair',3025,9224,0,{'levels':{'SLAYER':80}}),('Kalphite Lair',3226,3107,0,{}),
 ("Kuradal's Dungeon",1735,5312,1,{'levels':{'SLAYER':75},'special':'kuradal'}),
 ('Lumbridge Swamp Caves',3168,9572,0,{'special':'light'}),
 ("Mos Le'Harmless Cave",3748,9373,0,{'quests':['CABIN_FEVER'],'special':'light'}),
 ('Mourner Tunnels (Dark beasts)',2028,4637,0,{'quests':['MOURNINGS_ENDS_PART_II'],'levels':{'SLAYER':90}}),
 ('Poison Waste Dungeon',2321,4246,0,{'quests':['PATH_OF_GLOUPHRIE']}),
 ('Polypore Dungeon',4620,5458,0,{}),('Slayer Tower',3429,3534,0,{'quests':['PRIEST_IN_PERIL']}),
 ('Smoke Dungeon',3205,9379,0,{'special':'smoke'}),('Strykewyrm: Jungle',2480,2931,0,{'levels':{'SLAYER':73}}),
 ('Strykewyrm: Desert',3381,3150,0,{'levels':{'SLAYER':77}}),
 ('Strykewyrm: Ice',3422,5666,0,{'levels':{'SLAYER':93},'special':'ice-strykewyrm'}),
 ('Taverley Dungeon',2884,9798,0,{}),('Vyrewatches',3626,3364,0,{'quests':['LEGACY_OF_SEERGAZE']}),
 ('Waterbirth Island Dungeon',2523,3740,0,{})]:add('Slaying',label,x,y,plane,**rules)

for label,x,y,plane,rules in [
 ('Barrelchest',3803,2844,0,{'quests':['GREAT_BRAIN_ROBBERY']}),
 ('Bork',3143,5545,0,{}),('Chaos Elemental',3285,3921,0,{}),
 ('Chaos Fanatic',2981,3849,0,{'unavailable':'This boss encounter is not implemented yet.'}),
 ('Crazy archaeologist',2981,3690,0,{'unavailable':'This boss encounter is not implemented yet.'}),
 ('Glacors',4181,5723,0,{'quests':['RITUAL_OF_MAHJARRAT']}),
 ('Godwars Dungeon',2881,5310,2,{'special':'godwars','aliases':['God Wars','General Graardor',"Kree'arra",'Commander Zilyana',"K'ril Tsutsaroth",'Bandos','Armadyl','Saradomin','Zamorak']}),
 ('Nomad',1895,3177,0,{}),
 ('Scorpia',3232,3944,0,{'unavailable':'This boss encounter is not implemented yet.'}),
 ('Tormented Demons',2562,5739,0,{'quests':['WHILE_GUTHIX_SLEEPS']})]:add('Bossing',label,x,y,plane,**rules)

for label,x,y,plane,rules in [
 ('Agility: Gnome Stronghold Course',2474,3436,0,{}),
 ('Agility: Agility Pyramid',3356,2830,0,{'levels':{'AGILITY':30}}),
 ('Agility: Barbarian Outpost Course',2552,3556,0,{'levels':{'AGILITY':35},'special':'barcrawl'}),
 ('Agility: Ape Atoll Course',2755,2742,0,{'levels':{'AGILITY':48},'quests':['MONKEY_MADNESS']}),
 ('Agility: Wilderness Course',2998,3932,0,{'levels':{'AGILITY':52}}),
 ('Crafting: Crafting Guild (40 Crafting)',2933,3290,0,{'levels':{'CRAFTING':40}}),
 ('Dungeoneering',3450,3718,0,{}),
 ('Farming: Ardougne (Allot/Flw/Herb Patches)',2670,3375,0,{}),
 ('Farming: Catherby (Allot/Flw/Herb Patches)',2808,3463,0,{}),
 ('Farming: Canifis (Allot/Flw/Herb Patches)',3601,3526,0,{'quests':['PRIEST_IN_PERIL']}),
 ('Farming: South-Falador (Allot/Flw/Herb Patches)',3055,3307,0,{}),
 ('Farming: Fruit/Tree Patch',2437,3443,0,{}),('Farming: Bush Patch',3182,3357,0,{}),
 ('Fishing: Lumbridge',3240,3243,0,{}),('Fishing: Catherby',2843,3433,0,{}),
 ('Fishing: Karamja',2925,3179,0,{}),('Fishing: Barbarian Techniques',2498,3508,0,{}),
 ('Fishing: Fishing Guild (68 Fishing)',2610,3391,0,{'levels':{'FISHING':68}}),
 ('Fishing: Living Rock Caverns',3656,5114,0,{}),
 ('Herblore: Herb Cleaner & Mixer',3185,3424,0,{'unavailable':'The herb-cleaning and mixing service is not available yet.'}),
 ('Hunter: Falconry',2373,3606,0,{'levels':{'HUNTER':43}}),
 ('Hunter: Jungle',2525,2920,0,{}),('Hunter: Puro-Puro (Zanaris)',2426,4447,0,{'quests':['LOST_CITY']}),
 ('Hunter: Woodland',2360,3595,0,{}),('Mining: Rune Essence Mine',2911,4832,0,{'quests':['RUNE_MYSTERIES'],'special':'essence'}),
 ('Mining: Lumbridge (east)',3229,3147,0,{}),('Mining: Varrock (east)',3285,3366,0,{}),
 ('Mining: Barbarian Village (coal)',3082,3420,0,{}),('Mining: Al Kharid',3298,3300,0,{}),
 ('Mining: Mining Guild (60 Mining)',3019,3339,0,{'levels':{'MINING':60}}),
 ('Runecrafting: The Abyss',3059,4817,0,{'special':'abyss','quests':['RUNE_MYSTERIES']}),
 ('Runecrafting: Ourania Altar',2455,3231,0,{}),('Smithing: Blast Furnace',1940,4965,0,{'started':['GIANT_DWARF']}),
 ('Summoning: Obelisk',2924,3443,0,{'quests':['WOLF_WHISTLE']}),
 ('Thieving: Ardougne Market',2662,3305,0,{}),('Thieving: H.A.M hideout',3165,3251,0,{}),
 ('Thieving: Thieves Guild (24 Thieving)',3233,3235,0,{'quests':['BUYERS_AND_CELLARS'],'levels':{'THIEVING':24}}),
 ('Thieving: Dwarf Traders',2887,10188,0,{'started':['GIANT_DWARF']}),
 ('Woodcutting: Lumbridge',3209,3244,0,{}),('Woodcutting: Draynor Village',3092,3233,0,{}),
 ("Woodcutting: Seers' Village",2724,3485,0,{})]:add('Skilling',label,x,y,plane,**rules)

for label,x,y,cats in [
 ('Varrock Multi PvP',3241,3528,'Wilderness'),('West Green Dragons',2978,3616,'Wilderness'),
 ('Chaos Temple',3235,3622,'Wilderness,Skilling'),('East Green Dragons',3347,3673,'Wilderness'),
 ('Revenant Caves',3071,3649,'Wilderness'),('Wilderness Volcano',3170,3687,'Wilderness'),
 ('Bandit Camp',3037,3701,'Wilderness'),('Graveyard of Shadows',3148,3681,'Wilderness'),
 ('WildyWyrm',3160,3735,'Wilderness'),('Forgotten Cemetery',2976,3760,'Wilderness'),
 ('Deep Chaos Temple',2950,3820,'Wilderness,Skilling'),('Red Dragon Isle',3211,3861,'Wilderness'),
 ('Lava Maze',3030,3852,'Wilderness'),('Demonic Ruins',3288,3886,'Wilderness'),
 ('Frozen Waste Plateau',2974,3920,'Wilderness'),("Rogues' Castle",3285,3922,'Wilderness'),
 ('Resource Dungeon',3183,3934,'Wilderness'),('Mage Bank',2539,4716,'Wilderness')]:
 rules={}
 if label=='WildyWyrm':rules['unavailable']='This encounter is not available yet.'
 # Wilderness resource gate remains authoritative; no invented Dungeoneering requirement.
 if label=='Chaos Temple':rules['aliases']=['Prayer: Chaos Temple']
 if label=='Deep Chaos Temple':rules['aliases']=['Prayer: Deep Chaos Temple']
 add(cats,label,x,y,**rules)

for label,x,y,plane,rules in [
 ('All Fired Up: Varrock Palace',3205,3434,0,{'quests':['ALL_FIRED_UP']}),
 ('Castle Wars',2440,3090,0,{}),("Champions' Challenge",3191,3361,0,{'special':'champions'}),
 ('Duel Arena',3365,3275,0,{}),('Gamers Grotto',2970,9679,0,{}),
 ('Falador Party Room',3045,3376,0,{}),('Pest Control',2658,2659,0,{}),
 ('Soul Wars',1890,3177,0,{}),('Tears of Guthix',3251,9517,2,{'quests':['TEARS_OF_GUTHIX']}),
 ('Varrock Museum',3258,3445,0,{})]:add('Minigames',label,x,y,plane,**rules)

for label,x,y,plane,rules in [
 ('Al-Kharid',3293,3185,0,{}),('Ardougne',2662,3305,0,{}),('Brimhaven',2759,3178,0,{}),
 ('Burgh de Rott',3494,3211,0,{'quests':['IN_AID_OF_MYREQUE']}),('Burthorpe',2899,3544,0,{}),
 ('Camelot',2757,3477,0,{}),('Canifis',3497,3487,0,{'quests':['PRIEST_IN_PERIL']}),
 ('Catherby',2804,3434,0,{}),('Dorgesh-Kaan',2718,5361,0,{'quests':['DEATH_TO_DORGESHUUN']}),
 ('Draynor Village',3093,3244,0,{}),('Falador',2964,3378,0,{}),
 ('Isafdar',2196,3257,0,{'quests':['REGICIDE']}),('Karamja',2918,3176,0,{}),
 ('Keldagrim',2871,10173,0,{'started':['GIANT_DWARF']}),('Lighthouse',2509,3636,0,{'quests':['HORROR_FROM_DEEP']}),
 ('Lletya',2330,3172,0,{'started':['MOURNINGS_ENDS_PART_I']}),('Lumbridge',3222,3218,0,{}),
 ('Lunar Isle',2113,3915,0,{'quests':['LUNAR_DIPLOMACY']}),('Miscellania',2536,3863,0,{'quests':['FREMENNIK_TRIALS']}),
 ("Mort'ton",3486,3288,0,{'quests':['PRIEST_IN_PERIL']}),('Nardah',3428,2891,0,{}),
 ("Oo'glog",2567,2864,0,{'quests':['AS_A_FIRST_RESORT']}),
 ('Piscatoris Fishing Colony',2338,3690,0,{'quests':['SWAN_SONG']}),('Pollnivneach',3359,2994,0,{}),
 ('Port Khazard',2661,3159,0,{}),('Port Phasmatys',3687,3502,0,{'quests':['GHOSTS_AHOY']}),
 ('Port Sarim',3026,3217,0,{}),('Rellekka',2664,3674,0,{}),('Rimmington',2957,3214,0,{}),
 ('Shilo Village',2852,2954,0,{'quests':['SHILO_VILLAGE']}),('Sophanem',3294,2784,0,{'quests':['ICTHLARINS_LITTLE_HELPER']}),
 ('Tai Bwo Wannai',2780,3061,0,{}),('Taverley',2895,3453,0,{}),('Tree Gnome Stronghold',2464,3496,0,{}),
 ('TzHaar City',4651,5151,0,{}),('Uzer',3477,3093,0,{}),('Varrock',3213,3428,0,{}),
 ('West Ardougne',2539,3305,0,{'quests':['BIOHAZARD']}),('Yanille',2605,3093,0,{}),
 ('Zanaris',2452,4473,0,{'quests':['LOST_CITY']})]:add('Cities',label,x,y,plane,**rules)

path=Path('A:/dev/drynor/drynor-world-server/data/teleports/menu.json')
path.parent.mkdir(exist_ok=True)
path.write_text(json.dumps(rows,indent=2)+'\n')
print(len(rows),'reference destinations written; legacy destinations are merged by the server')
