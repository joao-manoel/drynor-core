import java.nio.file.*;
import com.jagex.game.runetek5.buffer.Packet;
import com.jagex.game.runetek5.config.rsinterface.Component;
public class IronmanClientProbe {
 public static void main(String[] args)throws Exception {
  Path root=Path.of("A:/dev/drynor/drynor-core/build/ironman-shop/staged/3");
  int total=0;
  for(int iface:new int[]{3088}){
   Component[] components=new Component[iface==3088?1200:800];
   for(int id=0;id<components.length;id++){
    byte[] bytes=Files.readAllBytes(root.resolve(iface+"/"+id+".bin"));
    Packet packet=new Packet(bytes);Component c=new Component();c.idHash=(iface<<16)|id;c.decode(packet);
    if(packet.currentPosition!=bytes.length)throw new IllegalStateException("Unread bytes: "+iface+":"+id);
    components[id]=c;total++;
   }
   Component main=components[0];
   if(main.baseWidth!=(iface==3088?486:190)||main.baseHeight!=(iface==3088?306:261))throw new IllegalStateException("Root dimensions");
   if(iface==3088)for(int slot=0;slot<42;slot++){
    int base=100+slot*6;
    for(int offset=1;offset<=5;offset++)if(components[base+offset].parentId!=((iface<<16)|base))throw new IllegalStateException("Card child parent");
    if(components[base+1].containerItemId!=-1)throw new IllegalStateException("Static icon unexpectedly has item");
   }
  }
  System.out.println("Native727 Component.decode consumed "+total+" components; packed roots and all42card parent contracts verified");
 }
}
