import java.nio.file.*;import java.util.*;import java.awt.*;import java.awt.image.*;import javax.imageio.*;import com.google.gson.*;import world.gregs.voidps.cache.*;import world.gregs.voidps.cache.definition.data.*;import world.gregs.voidps.cache.definition.decoder.*;import world.gregs.voidps.buffer.read.*;import org.drynor.tools.engine.window.OffscreenContext;import org.drynor.tools.engine.render.ObjIcons;
public class IronmanIcons {
 static ItemDefinition item(Cache c,int id){var d=new ItemDefinition();d.setId(id);new ItemDecoder().readLoop(d,new BufferReader(c.data(19,id>>>8,id&255,null)));return d;}
 public static void main(String[]args)throws Exception{
  Path root=Path.of("A:/dev/drynor"),build=root.resolve("drynor-core/build/ironman-shop/icons");Files.createDirectories(build);
  var catalog=JsonParser.parseString(Files.readString(root.resolve("drynor-world-server/data/ironman-shop/catalog.json"))).getAsJsonObject();
  try(Cache c=FileCache.Companion.load(root.resolve("cache").toString(),null,null,null,1.0,false)){
   if(args.length>0){for(String arg:args){int id=Integer.parseInt(arg);var all=new Gson().toJsonTree(item(c,id)).getAsJsonObject();var selected=new JsonObject();selected.addProperty("id",id);for(var e:all.entrySet())if(e.getKey().toLowerCase().matches(".*(name|cost|value|exchange|trade|noted|noteid).*"))selected.add(e.getKey(),e.getValue());System.out.println(selected);}return;}
   Set<Integer> ids=new TreeSet<>();
   for(var group:catalog.getAsJsonArray("categories"))for(var row:group.getAsJsonObject().getAsJsonArray("items")){
    var r=row.getAsJsonObject();int id=r.get("id").getAsInt();var d=item(c,id);var name=d.getName();if(d.getNotedTemplateId()!=-1)name=item(c,d.getNoteId()).getName();
    if(!name.equalsIgnoreCase(r.get("name").getAsString()))throw new IllegalStateException("Runtime name mismatch "+id+" "+name+" != "+r.get("name"));ids.add(id);
   }
   ids.add(995);OffscreenContext.INSTANCE.open();
   try{var icons=new ObjIcons(c,null);try{for(int id:ids){var icon=icons.icon(id);if(icon==null)throw new IllegalStateException("Missing native icon "+id);var image=new BufferedImage(36,32,BufferedImage.TYPE_INT_ARGB);image.setRGB(0,0,36,32,icon.getPixels(),0,36);ImageIO.write(image,"png",build.resolve(id+".png").toFile());}}finally{icons.cleanup();}}finally{OffscreenContext.INSTANCE.close();}
   System.out.println("Native Ironman Shop catalog icons rendered: "+ids.size());
  }
 }
}
