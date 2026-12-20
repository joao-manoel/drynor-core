import java.nio.file.*;import java.awt.*;import java.awt.image.*;import javax.imageio.*;import com.google.gson.*;
/** Normalizes generated alpha sprites into native 32x32 cache frames. No cache writes. */
class ImportIcons {
 public static void main(String[] args)throws Exception {
  Path project=Path.of("A:/dev/drynor"),root=project.resolve("drynor-core/tools/assets/teleport-manager");
  var list=JsonParser.parseString(Files.readString(root.resolve("generated-manifest.json"))).getAsJsonArray();
  BufferedImage sheet=new BufferedImage(900,110,BufferedImage.TYPE_INT_ARGB);Graphics2D sg=sheet.createGraphics();sg.setColor(new Color(0x454035));sg.fillRect(0,0,900,110);int index=0;
  for(var e:list){var entry=e.getAsJsonObject();int id=entry.get("id").getAsInt();var image=ImageIO.read(root.resolve(entry.get("source").getAsString()).toFile());if(!image.getColorModel().hasAlpha())throw new IllegalStateException("Missing alpha "+id);
   int minx=image.getWidth(),miny=image.getHeight(),maxx=-1,maxy=-1,clear=0;
   for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++){int a=image.getRGB(x,y)>>>24;if(a<8)clear++;if(a>32){minx=Math.min(minx,x);miny=Math.min(miny,y);maxx=Math.max(maxx,x);maxy=Math.max(maxy,y);}}
   if(clear==0||maxx<0)throw new IllegalStateException("Opaque or empty sprite "+id);
   int w=maxx-minx+1,h=maxy-miny+1;double scale=Math.min(30.0/w,30.0/h);int dw=(int)Math.round(w*scale),dh=(int)Math.round(h*scale);
   BufferedImage out=new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);Graphics2D g=out.createGraphics();g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.drawImage(image,(32-dw)/2,(32-dh)/2,(32-dw)/2+dw,(32-dh)/2+dh,minx,miny,maxx+1,maxy+1,null);g.dispose();
   Path dest=project.resolve("cache-unpacked/graphics/"+id+"/0.png");Files.createDirectories(dest.getParent());ImageIO.write(out,"png",dest.toFile());
   sg.drawImage(out,index*100+34,8,null);sg.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);sg.drawImage(out,index*100+18,45,64,64,null);index++;
   System.out.println(id+" "+entry.get("name").getAsString()+": alpha checked, 32x32");
  }
  sg.dispose();ImageIO.write(sheet,"png",project.resolve("DOCS/world/teleport-manager/refined-icons.png").toFile());
 }
}
