import java.nio.file.*;
import java.util.*;
import java.security.MessageDigest;
import com.google.gson.*;
import world.gregs.voidps.cache.*;
import world.gregs.voidps.cache.store.ArchiveGroup;
import world.gregs.voidps.cache.source.*;
import world.gregs.voidps.cache.source.codec.*;
import world.gregs.voidps.cache.definition.data.*;
import world.gregs.voidps.cache.definition.decoder.*;
import world.gregs.voidps.buffer.read.*;
import org.drynor.tools.osrs.*;

/** Change only the two merchant appearances; preserve every neighboring NPC. */
public class MerchantModels {
 static final Path ROOT=Path.of("A:/dev/drynor"), OUT=ROOT.resolve("drynor-core/build/ironman-shop/merchant-models");
 static final int[][] PAIRS={{16001,239},{16002,605}};
 static Cache cache(){return FileCache.Companion.load(ROOT.resolve("cache").toString(),null,null,null,1.0,false);}
 static NPCDefinition decode(int id,byte[] bytes){var n=new NPCDefinition();n.setId(id);new NPCDecoder(true).readLoop(n,new BufferReader(bytes));return n;}
 static String hash(byte[] b)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
 static Map<String,String> outside(Cache c)throws Exception{var m=new TreeMap<String,String>();for(int i=0;i<c.indexCount();i++)for(int a:c.archiveIds(i))if(i!=18||a!=125)m.put(i+"/"+a,hash(c.container(i,a)));return m;}
 static void stage()throws Exception{
  Files.createDirectories(OUT);
  try(Cache c=cache()){
   for(int[] pair:PAIRS){int id=pair[0],nativeId=pair[1];byte[] old=c.data(18,id>>>7,id&127,null), original=c.data(18,nativeId>>>7,nativeId&127,null);
    if(old==null||original==null)throw new IllegalStateException("Missing NPC");
    Files.write(OUT.resolve(id+".before.bin"),old);Files.write(OUT.resolve(nativeId+".native.bin"),original);
    var identity=decode(id,old);var n=decode(nativeId,original);n.setId(id);n.setName(identity.getName());n.setRawOptions(identity.getRawOptions());n.setOptions(identity.getOptions());n.setWalkMask(identity.getWalkMask());
    var order=Arrays.stream(n.getOpcodeOrder()).filter(op->!(op>=30&&op<=34)&&!(op>=150&&op<=154)).boxed().collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    order.add(30);if(!order.contains(119))order.add(119);n.setOpcodeOrder(order.stream().mapToInt(Integer::intValue).toArray());
    Files.writeString(ROOT.resolve("cache-unpacked/config_npc/"+id+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(n)+"\n");
   }
  }
  var tree=SourceTree.Companion.open(ROOT.resolve("cache-unpacked").toFile());var p=SourceCodecs.INSTANCE.codec(18).pack(tree.indexDirectory(18),125,tree.metadata(18).archive(125));var files=ArchiveGroup.INSTANCE.split(p.getGroup(),p.getFileIds()).getFiles();
  for(int[] pair:PAIRS){int slot=Arrays.binarySearch(p.getFileIds(),pair[0]&127);byte[] b=files.get(slot);var n=decode(pair[0],b);var expected=decode(pair[1],Files.readAllBytes(OUT.resolve(pair[1]+".native.bin")));
   if(!Arrays.equals(n.getModelIds(),expected.getModelIds())||!Arrays.equals(n.getDialogueModels(),expected.getDialogueModels())||n.getRenderEmote()!=expected.getRenderEmote()||!"Trade".equals(n.getOptions()[0])||n.getOptions()[1]!=null)throw new IllegalStateException("Visual/action mismatch");
   Files.write(OUT.resolve(pair[0]+".after.bin"),b);
  }
  System.out.println("Staged Iron Guide=605 and Home Merchant=239 with native models, remaps, heads and BAS.");
 }
 static void install()throws Exception{
  var assets=new ArrayList<InfernoAssetWriter.Asset>();Map<String,String> untouched;var neighbors=new TreeMap<Integer,byte[]>();
  try(Cache c=cache()){
   for(int[] pair:PAIRS){int id=pair[0];if(!Arrays.equals(c.data(18,125,id&127,null),Files.readAllBytes(OUT.resolve(id+".before.bin"))))throw new IllegalStateException("Baseline changed");assets.add(new InfernoAssetWriter.Asset(18,125,id&127,Files.readAllBytes(OUT.resolve(id+".after.bin")),true,null));}
   for(int f:c.files(18,125))if(f!=1&&f!=2)neighbors.put(f,c.data(18,125,f,null));untouched=outside(c);
  }
  InfernoAssetWriter.INSTANCE.write(ROOT.resolve("cache"),assets);
  try(Cache c=cache()){
   for(var a:assets)if(!Arrays.equals(a.getBytes(),c.data(18,125,a.getFile(),null)))throw new IllegalStateException("Readback failed");
   for(var e:neighbors.entrySet())if(!Arrays.equals(e.getValue(),c.data(18,125,e.getKey(),null)))throw new IllegalStateException("Neighbor changed");
   if(!untouched.equals(outside(c)))throw new IllegalStateException("Unrelated archive changed");
   Path metadata=ROOT.resolve("cache-unpacked/config_npc/index.json");var json=JsonParser.parseString(Files.readString(metadata)).getAsJsonObject();var archive=json.getAsJsonObject("archives").getAsJsonObject("125");archive.addProperty("version",c.archiveVersion(18,125));archive.addProperty("compression","gzip");Files.writeString(metadata,new GsonBuilder().setPrettyPrinting().create().toJson(json)+"\n");
   Files.writeString(OUT.resolve("readback.json"),new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("npcIds",List.of(16001,16002),"unchangedArchives",untouched.size(),"unchangedNpcNeighbors",neighbors.size(),"archiveVersion",c.archiveVersion(18,125),"readback",true)));
  }
  System.out.println("Readback passed; preserved "+untouched.size()+" archives and "+neighbors.size()+" NPC neighbors.");
 }
 public static void main(String[]args)throws Exception{if(args.length!=1)throw new IllegalArgumentException("stage or install");if(args[0].equals("stage"))stage();else if(args[0].equals("install"))install();else throw new IllegalArgumentException("stage or install");}
}
