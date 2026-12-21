import java.nio.file.*;import java.awt.*;import java.awt.image.*;import javax.imageio.ImageIO;
/** Convert the generated source art to the native 16px interface sprite. */
public class ExperienceSprite {
 public static void main(String[] a)throws Exception{
  var source=ImageIO.read(Path.of(a[0]).toFile());
  var sprite=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);var g=sprite.createGraphics();
  g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
  g.drawImage(source,0,0,16,16,null);g.dispose();
  Path out=Path.of(a[1]);Files.createDirectories(out.getParent());ImageIO.write(sprite,"png",out.toFile());
 }
}
