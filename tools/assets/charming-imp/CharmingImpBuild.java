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
import org.drynor.tools.osrs.*;

/** A bounded local install; consumers must be stopped before passing install. */
public class CharmingImpBuild {
 static final Path ROOT=Path.of("A:/dev/drynor"),BUILD=ROOT.resolve("drynor-core/build/charming-imp");
 static final Set<String> SCOPE=Set.of("3/3083","3/3087","8/13230","19/99");
 static Cache cache(){return FileCache.Companion.load(ROOT.resolve("cache").toString(),null,null,null,1.0,false);}
 static String hash(byte[] b)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
 static Map<String,String> outside(Cache c)throws Exception{var m=new TreeMap<String,String>();for(int i=0;i<c.indexCount();i++)for(int a:c.archiveIds(i))if(!SCOPE.contains(i+"/"+a))m.put(i+"/"+a,hash(c.container(i,a)));return m;}
 static ItemDefinition item(byte[] bytes)throws Exception{var d=new ItemDefinition();d.setId(25350);var in=new BufferReader(bytes);var decoder=new ItemDecoder();var method=ItemDecoder.class.getDeclaredMethod("read",ItemDefinition.class,int.class,world.gregs.voidps.buffer.read.Reader.class);method.setAccessible(true);while(true){int op=in.readUnsignedByte();if(op==0)break;method.invoke(decoder,d,op,in);}return d;}
 static void baseline(Cache c,SourceTree tree,int i,int a,Path folder)throws Exception{var p=SourceCodecs.INSTANCE.codec(i).pack(folder,a,tree.metadata(i).archive(a));var fs=ArchiveGroup.INSTANCE.split(p.getGroup(),p.getFileIds()).getFiles();for(int n=0;n<fs.size();n++)if(!Arrays.equals(fs.get(n),c.data(i,a,p.getFileIds()[n],null)))throw new IllegalStateException("Source/runtime baseline mismatch "+i+"/"+a+"/"+p.getFileIds()[n]);}
 public static void main(String[] args)throws Exception{
  var tree=SourceTree.Companion.open(ROOT.resolve("cache-unpacked").toFile());var assets=new ArrayList<InfernoAssetWriter.Asset>();var beforeGroups=new TreeMap<String,byte[]>();var refs=new TreeMap<Integer,byte[]>();Map<String,String> unaffected;var siblings=new TreeMap<Integer,byte[]>();
  try(Cache c=cache()){
   if(c.container(3,3087)!=null||c.container(8,13230)!=null)throw new IllegalStateException("New interface/sprite occupied");
   baseline(c,tree,3,3083,BUILD.resolve("baseline-source/interfaces"));
   baseline(c,tree,19,99,BUILD.resolve("baseline-source/config_obj"));
   for(int sprite:new int[]{297,494,495,496,535,820,821,822,823,824,825,826,827,1124,3302,3303,913,914,915,916,917,918,919,920,13130})baseline(c,tree,8,sprite,tree.indexDirectory(8));
   for(int iface:new int[]{3083,3087}){
    var p=SourceCodecs.INSTANCE.codec(3).pack(tree.indexDirectory(3),iface,tree.metadata(3).archive(iface));var fs=ArchiveGroup.INSTANCE.split(p.getGroup(),p.getFileIds()).getFiles();if(fs.size()!=(iface==3083?170:256))throw new IllegalStateException("Component count");
    for(int n=0;n<fs.size();n++){int f=p.getFileIds()[n];byte[] bytes=fs.get(n);var d=new InterfaceComponentDefinition();d.setId((iface<<16)|f);new InterfaceDecoder().read(d,new BufferReader(bytes));Path out=BUILD.resolve("staged/3/"+iface+"/"+f+".bin");Files.createDirectories(out.getParent());Files.write(out,bytes);assets.add(new InfernoAssetWriter.Asset(3,iface,f,bytes,c.data(3,iface,f,null)!=null,null));}
   }
   var graphic=SourceCodecs.INSTANCE.codec(8).pack(tree.indexDirectory(8),13230,tree.metadata(8).archive(13230));
   var frames=ArchiveGroup.INSTANCE.split(graphic.getGroup(),graphic.getFileIds()).getFiles();
   for(int n=0;n<frames.size();n++)assets.add(new InfernoAssetWriter.Asset(8,13230,graphic.getFileIds()[n],frames.get(n),false,null));
   var p=SourceCodecs.INSTANCE.codec(19).pack(tree.indexDirectory(19),99,tree.metadata(19).archive(99));var fs=ArchiveGroup.INSTANCE.split(p.getGroup(),p.getFileIds()).getFiles();boolean found=false;
   for(int n=0;n<fs.size();n++)if(p.getFileIds()[n]==6){byte[] bytes=fs.get(n);var old=item(c.data(19,99,6,null));var next=item(bytes);if(!"Configure".equals(next.getOptions()[2])||next.getOptions()[3]!=null)throw new IllegalStateException("Item options");var json=new Gson();var a=json.toJsonTree(old).getAsJsonObject();var b=json.toJsonTree(next).getAsJsonObject();a.remove("options");b.remove("options");if(!a.equals(b))throw new IllegalStateException("Item visuals/other fields changed");Path out=BUILD.resolve("staged/19/99/6.bin");Files.createDirectories(out.getParent());Files.write(out,bytes);assets.add(new InfernoAssetWriter.Asset(19,99,6,bytes,true,null));found=true;}
   if(!found)throw new IllegalStateException("Missing item");
   for(int f:c.files(19,99))if(f!=6)siblings.put(f,c.data(19,99,f,null));
   unaffected=outside(c);beforeGroups.put("3/3083",c.container(3,3083));beforeGroups.put("19/99",c.container(19,99));
  }
  System.out.println("Staged"+assets.size()+" assets; item only loses toolbelt option; native dependencies and Git baseline match runtime");
  if(args.length==0)return;
  try(var s=FileStore.Companion.open(ROOT.resolve("cache").toFile(),false)){for(int i:new int[]{3,8,19})refs.put(i,s.read(255,i));}
  try{
   InfernoAssetWriter.INSTANCE.write(ROOT.resolve("cache"),assets);var versions=new TreeMap<String,Integer>();
   try(Cache c=cache()){
    for(var a:assets)if(!Arrays.equals(a.getBytes(),c.data(a.getIndex(),a.getArchive(),a.getFile(),null)))throw new IllegalStateException("Readback");
    if(!unaffected.equals(outside(c)))throw new IllegalStateException("Unrelated archives changed");for(var e:siblings.entrySet())if(!Arrays.equals(e.getValue(),c.data(19,99,e.getKey(),null)))throw new IllegalStateException("Item neighbor changed");
    for(var k:new int[][]{{3,3083},{3,3087},{8,13230},{19,99}}){int v=c.archiveVersion(k[0],k[1]);versions.put(k[0]+"/"+k[1],v);Path meta=tree.indexDirectory(k[0]).resolve("index.json");String text=Files.readString(meta);text=text.replaceFirst("(\\\""+k[1]+"\\\"\\s*:\\s*\\{\\s*\\\"version\\\"\\s*:\\s*)[0-9]+","$1"+v);text=text.replaceFirst("(\\\""+k[1]+"\\\"\\s*:\\s*\\{[^}]*?\\\"compression\\\"\\s*:\\s*)\\\"[^\\\"]+\\\"","$1\"gzip\"");Files.writeString(meta,text);}
   }
   Files.writeString(BUILD.resolve("readback.json"),new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("assets",assets.size(),"unrelatedArchives",unaffected.size(),"itemNeighbors",siblings.size(),"versions",versions,"readback",true)));
   System.out.println("Installed"+assets.size()+" assets; readback passed; unchanged archives="+unaffected.size()+", itemneighbors="+siblings.size());
  }catch(Throwable failure){try(var s=FileStore.Companion.open(ROOT.resolve("cache").toFile(),true)){s.remove(3,3087);s.remove(8,13230);for(var e:beforeGroups.entrySet()){var k=e.getKey().split("/");s.write(Integer.parseInt(k[0]),Integer.parseInt(k[1]),e.getValue());}for(var e:refs.entrySet())s.write(255,e.getKey(),e.getValue());}throw failure;}
 }
}
