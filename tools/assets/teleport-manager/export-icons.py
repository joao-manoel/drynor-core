"""Render the native red dragon mask into a cache sprite, preserving the game's model/palette."""
from pathlib import Path
import subprocess
ROOT=Path('A:/dev/drynor/drynor-core')
BUILD=ROOT/'build/teleport-manager'
JAVA=Path('C:/Users/netoc/.jdks/temurin-26/jdk-26.0.2.1+1/bin')
source=r'''
import java.nio.file.*;import java.awt.image.*;import javax.imageio.*;
import world.gregs.voidps.cache.*;import world.gregs.voidps.cache.source.*;
import org.drynor.tools.engine.window.OffscreenContext;import org.drynor.tools.engine.render.ObjIcons;
public class NativeTeleportIcon {
 public static void main(String[] args)throws Exception {
  Path root=Path.of("A:/dev/drynor"),source=root.resolve("cache-unpacked");
  var tree=SourceTree.Companion.open(source.toFile());
  try(Cache c=FileCache.Companion.load(root.resolve("cache").toString(),null,null,null,1.0,false)) {
   for(int id:new int[]{13200,13201}) if(c.container(8,id)!=null || tree.metadata(8).archive(id)!=null)throw new IllegalStateException("Sprite occupied "+id);
   OffscreenContext.INSTANCE.open();
   try {
    var icons=new ObjIcons(c,null);
    try {
     for(int[] entry:new int[][]{{13200,19287},{13201,13263}}) {
     var icon=icons.icon(entry[1]);if(icon==null)throw new IllegalStateException("Native mask model unavailable");
     var image=new BufferedImage(36,32,BufferedImage.TYPE_INT_ARGB);image.setRGB(0,0,36,32,icon.getPixels(),0,36);
     Path output=source.resolve("graphics/"+entry[0]+"/0.png");Files.createDirectories(output.getParent());ImageIO.write(image,"png",output.toFile());
     System.out.println("Exported native item "+entry[1]+" as 36x32 sprite "+entry[0]+"; packed cache unchanged");
     }
    }finally { icons.cleanup(); }
   }finally { OffscreenContext.INSTANCE.close(); }
  }
 }
}
'''
path=BUILD/'NativeTeleportIcon.java';path.write_text(source)
cp=str(ROOT/'tools/build/install/tools/lib/*')
subprocess.run([str(JAVA/'javac.exe'),'-cp',cp,str(path)],check=True)
subprocess.run([str(JAVA/'java.exe'),'--enable-native-access=ALL-UNNAMED','-cp',cp+';'+str(BUILD),'NativeTeleportIcon'],check=True)
