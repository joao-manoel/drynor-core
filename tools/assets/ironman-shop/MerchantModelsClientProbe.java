import java.nio.file.*;
/** Uses the actual 727 client decoder and visual assertions. */
public class MerchantModelsClientProbe {
 public static void main(String[] args)throws Exception {
  Path p=Path.of("A:/dev/drynor/drynor-core/build/ironman-shop/merchant-models");
  for(int[] pair:new int[][]{{16001,239},{16002,605}}){
   var nativeNpc=IronmanNpcClientProbe.decode(Files.readAllBytes(p.resolve(pair[1]+".native.bin")));
   var custom=IronmanNpcClientProbe.decode(Files.readAllBytes(p.resolve(pair[0]+".after.bin")));
   IronmanNpcClientProbe.visual(nativeNpc,custom);
   String name=pair[0]==16001?"Home Merchant":"Iron Guide";
   if(!name.equals(custom.name)||!"Trade".equals(custom.actions[0]))throw new IllegalStateException("Identity mismatch");
   for(int i=1;i<custom.actions.length;i++)if(custom.actions[i]!=null)throw new IllegalStateException("Extra action");
  }
  System.out.println("Actual 727 client decoded both native/custom pairs; appearances/BAS and Trade-only identity verified.");
 }
}
