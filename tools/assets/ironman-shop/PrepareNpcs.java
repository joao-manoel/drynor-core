import java.nio.file.*;
import java.util.*;
import com.google.gson.*;
import world.gregs.voidps.cache.*;
import world.gregs.voidps.cache.definition.data.*;
import world.gregs.voidps.cache.definition.decoder.*;
import world.gregs.voidps.buffer.read.*;
/** Clone complete native visual definitions, preserving visual opcode order. Source only. */
public class PrepareNpcs {
 static final Path ROOT=Path.of("A:/dev/drynor"), BUILD=ROOT.resolve("drynor-core/build/ironman-shop");
 static NPCDefinition read(Cache c,int id)throws Exception {
  byte[] bytes=c.data(18,id>>>7,id&127,null);
  if(bytes==null)throw new IllegalStateException("Missing NPC "+id);
  Files.write(BUILD.resolve("npc-"+id+".baseline.bin"),bytes);
  var npc=new NPCDefinition();npc.setId(id);new NPCDecoder(true).readLoop(npc,new BufferReader(bytes));return npc;
 }
 static void identity(NPCDefinition npc,int id,String name,String... actions)throws Exception {
  npc.setId(id);npc.setName(name);String[] raw=new String[10],options=new String[6];options[5]="Examine";
  for(int i=0;i<actions.length;i++){raw[i]=actions[i];options[i]=actions[i];}
  npc.setRawOptions(raw);npc.setOptions(options);npc.setWalkMask((byte)1);
  var order=Arrays.stream(npc.getOpcodeOrder()).filter(op->!(op>=30&&op<=34)&&!(op>=150&&op<=154)).boxed().collect(java.util.stream.Collectors.toCollection(ArrayList::new));
  for(int i=0;i<actions.length;i++)order.add(30+i);
  if(!order.contains(119))order.add(119);
  npc.setOpcodeOrder(order.stream().mapToInt(Integer::intValue).toArray());
  Files.writeString(ROOT.resolve("cache-unpacked/config_npc/"+id+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(npc)+"\n");
 }
 public static void main(String[]args)throws Exception {
  Files.createDirectories(BUILD);
  try(Cache c=FileCache.Companion.load(ROOT.resolve("cache").toString(),null,null,null,1.0,false)) {
   if(c.container(3,3088)!=null||c.container(12,6817)!=null||c.data(18,125,2,null)!=null)throw new IllegalStateException("Allocated ID occupied");
   read(c,16000);
   identity(read(c,2059),16000,"Drynor Guide","Talk-to","Teleport");
   identity(read(c,549),16002,"Iron Guide","Trade");
   System.out.println("IDs vacant:3088/6817/16002; Guide native2059; Iron Guide native Horvik549 including models, recolours, retextures and render emote4.");
  }
 }
}
