import java.nio.file.*;
import java.util.*;
import java.security.MessageDigest;
import com.google.gson.*;
import world.gregs.voidps.cache.*;
import world.gregs.voidps.cache.store.*;
import world.gregs.voidps.cache.store.FileStore;
import world.gregs.voidps.cache.source.*;
import world.gregs.voidps.cache.source.codec.*;
import world.gregs.voidps.cache.definition.data.*;
import world.gregs.voidps.cache.definition.decoder.*;
import world.gregs.voidps.buffer.read.*;
import org.drynor.cs2.*;
import org.drynor.tools.osrs.*;
/** Selective asset staging. Pass install only with cache consumers stopped. */
public class IronmanShopBuild {
 static final Path ROOT=Path.of("A:/dev/drynor"),BUILD=ROOT.resolve("drynor-core/build/ironman-shop");
 static final Set<String>SCOPE=Set.of("3/3088","12/6817","18/125");
 static Cache cache(){return FileCache.Companion.load(ROOT.resolve("cache").toString(),null,null,null,1.0,false);}
 static String hash(byte[]b)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
 static Map<String,String>outside(Cache c)throws Exception{var m=new TreeMap<String,String>();for(int i=0;i<c.indexCount();i++)for(int a:c.archiveIds(i))if(!SCOPE.contains(i+"/"+a))m.put(i+"/"+a,hash(c.container(i,a)));return m;}
 static NPCDefinition npc(byte[]b,int id){var d=new NPCDefinition();d.setId(id);new NPCDecoder(true).readLoop(d,new BufferReader(b));return d;}
 static void appearance(NPCDefinition a,NPCDefinition b){var gson=new Gson();var x=gson.toJsonTree(a).getAsJsonObject();var y=gson.toJsonTree(b).getAsJsonObject();for(String k:new String[]{"id","name","options","rawOptions","walkMask","opcodeOrder"}){x.remove(k);y.remove(k);}if(!x.equals(y))throw new IllegalStateException("NPC visual closure changed");}
 static void dependencies(Cache c,SourceTree t)throws Exception{
  for(int id:new int[]{2059,549}){
   int archive=id>>>7,file=id&127;
   var packed=SourceCodecs.INSTANCE.codec(18).pack(t.indexDirectory(18),archive,t.metadata(18).archive(archive));
   var files=ArchiveGroup.INSTANCE.split(packed.getGroup(),packed.getFileIds()).getFiles();boolean found=false;
   for(int n=0;n<files.size();n++)if(packed.getFileIds()[n]==file){found=true;if(!Arrays.equals(files.get(n),c.data(18,archive,file,null)))throw new IllegalStateException("Native NPC source/runtime mismatch "+id);}
   if(!found)throw new IllegalStateException("Missing native NPC source "+id);
   var nativeNpc=npc(c.data(18,archive,file,null),id);
   for(int model:nativeNpc.getModelIds())if(c.data(7,model,0,null)==null)throw new IllegalStateException("Missing native NPC model "+model);
  }
  for(int sprite:new int[]{297,494,495,496,535,820,821,822,823,824,825,826,827,1124,913,914,915,916,917,918,919,920,13229}){
   var p=SourceCodecs.INSTANCE.codec(8).pack(t.indexDirectory(8),sprite,t.metadata(8).archive(sprite));var fs=ArchiveGroup.INSTANCE.split(p.getGroup(),p.getFileIds()).getFiles();for(int n=0;n<fs.size();n++)if(!Arrays.equals(fs.get(n),c.data(8,sprite,p.getFileIds()[n],null)))throw new IllegalStateException("Sprite source/runtime mismatch "+sprite);
  }
 }
 public static void main(String[]args)throws Exception{
  boolean install=args.length==1&&args[0].equals("install");if(args.length>0&&!install)throw new IllegalArgumentException("Expected no argument or install");
  var tree=SourceTree.Companion.open(ROOT.resolve("cache-unpacked").toFile());var assets=new ArrayList<InfernoAssetWriter.Asset>();var siblings=new TreeMap<Integer,byte[]>();Map<String,String>unaffected;byte[]beforeNpc;var refs=new TreeMap<Integer,byte[]>();
  try(Cache c=cache()){
   if(c.container(3,3088)!=null||c.container(12,6817)!=null||c.data(18,125,2,null)!=null)throw new IllegalStateException("New IDs occupied");
   for(int id:new int[]{16000,2059,549})if(!Arrays.equals(Files.readAllBytes(BUILD.resolve("npc-"+id+".baseline.bin")),c.data(18,id>>>7,id&127,null)))throw new IllegalStateException("Runtime NPC baseline changed "+id);
   dependencies(c,tree);
   for(int[]k:new int[][]{{3,3088},{12,6817},{18,125}}){int i=k[0],a=k[1];var p=SourceCodecs.INSTANCE.codec(i).pack(tree.indexDirectory(i),a,tree.metadata(i).archive(a));var fs=ArchiveGroup.INSTANCE.split(p.getGroup(),p.getFileIds()).getFiles();if(i==3&&fs.size()!=1200)throw new IllegalStateException("Component count");
    for(int n=0;n<fs.size();n++){int f=p.getFileIds()[n];if(i==18&&f!=0&&f!=2)continue;byte[]b=fs.get(n);
     if(i==3){var d=new InterfaceComponentDefinition();d.setId((a<<16)|f);new InterfaceDecoder().read(d,new BufferReader(b));}
     if(i==12&&!Arrays.equals(b,Cs2Codec.INSTANCE.encode(Cs2Codec.INSTANCE.decode(b))))throw new IllegalStateException("CS2 roundtrip");
     if(i==18){var next=npc(b,16000+f);var base=npc(c.data(18,f==0?2059>>>7:549>>>7,f==0?2059&127:549&127,null),f==0?2059:549);appearance(base,next);if(next.getWalkMask()!=1)throw new IllegalStateException("NPC not static");if(f==0&&(!next.getName().equals("Drynor Guide")||!"Talk-to".equals(next.getOptions()[0])||!"Teleport".equals(next.getOptions()[1])))throw new IllegalStateException("Guide identity");if(f==2&&(!next.getName().equals("Iron Guide")||!"Trade".equals(next.getOptions()[0])||next.getOptions()[1]!=null||next.getOptions()[2]!=null))throw new IllegalStateException("Merchant actions");}
     Path out=BUILD.resolve("staged/"+i+"/"+a+"/"+f+".bin");Files.createDirectories(out.getParent());Files.write(out,b);assets.add(new InfernoAssetWriter.Asset(i,a,f,b,i==18&&f==0,null));
    }
   }
   beforeNpc=c.container(18,125);for(int f:c.files(18,125))if(f!=0&&f!=2)siblings.put(f,c.data(18,125,f,null));unaffected=install?outside(c):Map.of();
  }
  System.out.println("Staged "+assets.size()+" assets; native interface/NPC decode, visual equality, dependency baseline and CS2 roundtrip passed");if(!install)return;
  try(var s=FileStore.Companion.open(ROOT.resolve("cache").toFile(),false)){for(int i:new int[]{3,12,18})refs.put(i,s.read(255,i));}
  try{
   InfernoAssetWriter.INSTANCE.write(ROOT.resolve("cache"),assets);var versions=new TreeMap<String,Integer>();
   try(Cache c=cache()){
    for(var a:assets)if(!Arrays.equals(a.getBytes(),c.data(a.getIndex(),a.getArchive(),a.getFile(),null)))throw new IllegalStateException("Readback");
    if(!unaffected.equals(outside(c)))throw new IllegalStateException("Unrelated archives changed");for(var e:siblings.entrySet())if(!Arrays.equals(e.getValue(),c.data(18,125,e.getKey(),null)))throw new IllegalStateException("NPC neighbor changed");
    for(var k:new int[][]{{3,3088},{12,6817},{18,125}}){int v=c.archiveVersion(k[0],k[1]);versions.put(k[0]+"/"+k[1],v);Path meta=tree.indexDirectory(k[0]).resolve("index.json");String text=Files.readString(meta);text=text.replaceFirst("(\\\""+k[1]+"\\\"\\s*:\\s*\\{\\s*\\\"version\\\"\\s*:\\s*)[0-9]+","$1"+v);text=text.replaceFirst("(\\\""+k[1]+"\\\"\\s*:\\s*\\{[^}]*?\\\"compression\\\"\\s*:\\s*)\\\"[^\\\"]+\\\"","$1\"gzip\"");Files.writeString(meta,text);}
   }
   Files.writeString(BUILD.resolve("readback.json"),new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("assets",assets.size(),"unrelatedArchives",unaffected.size(),"npcNeighbors",siblings.size(),"versions",versions,"readback",true)));
   System.out.println("Installed/read back; unrelated archives="+unaffected.size()+", NPC neighbors="+siblings.size());
  }catch(Throwable failure){try(var s=FileStore.Companion.open(ROOT.resolve("cache").toFile(),true)){s.remove(3,3088);s.remove(12,6817);s.write(18,125,beforeNpc);for(var e:refs.entrySet())s.write(255,e.getKey(),e.getValue());}throw failure;}
 }
}

