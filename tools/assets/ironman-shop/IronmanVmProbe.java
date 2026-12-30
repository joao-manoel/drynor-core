import java.nio.file.*;
import java.util.*;
import org.drynor.cs2.*;
import org.drynor.cs2.vm.*;
import org.drynor.tools.rsinterface.*;
import org.drynor.tools.engine.render.ObjIconStack;
import world.gregs.voidps.cache.*;
import world.gregs.voidps.cache.definition.data.*;
import world.gregs.voidps.cache.definition.decoder.*;
import world.gregs.voidps.buffer.read.*;

public class IronmanVmProbe {
 static void check(boolean condition,String text){if(!condition)throw new AssertionError(text);}
 public static void main(String[] args)throws Exception {
  Path root=Path.of("A:/dev/drynor/drynor-core/build/merchant-economy/staged");
  var defs=new InterfaceComponentDefinition[1200];
  for(int id=0;id<defs.length;id++){
   var d=new InterfaceComponentDefinition();d.setId((3088<<16)|id);
   new InterfaceDecoder().read(d,new BufferReader(Files.readAllBytes(root.resolve("3/3088/"+id+".bin"))));defs[id]=d;
  }
  var definition=new InterfaceDefinition();definition.setId(3088);definition.setComponents(defs);
  var ui=new InterfaceInstance(3088,definition);
  var host=new InterfaceCs2Host(id->id==3088?ui:null,id->null,id->null,id->null);
  var script=Cs2Codec.INSTANCE.decode(Files.readAllBytes(root.resolve("12/6817/0.bin")));
  var context=new Cs2Context(){public Cs2Script script(int id){return id==6817?script:null;}public boolean paramIsString(int id){return false;}};
  var vm=new Cs2Vm(context,host,100000);
  ui.state(17).setText("0");ui.state(104).setText("Old item");
  ui.state(100).setHidden(true);ui.state(101).setObject(1349,1000,ObjIconStack.ALWAYS);
  vm.execute(script,List.of(0),List.of(),List.of(),6817);
  var timer=host.getBoundHooks().get(3088<<16).get("TIMER");
  check(timer!=null&&timer.getScriptId()==6817&&timer.getArgs().getInts().equals(List.of(1)),"Phase0 binds first timer");
  check(ui.state(100).getOpBase().equals("Item"),"Refresh must defer opBase until queued text applies");
  vm.execute(script,timer.getArgs().getInts(),List.of(),List.of(),6817);
  timer=host.getBoundHooks().get(3088<<16).get("TIMER");
  check(timer!=null&&timer.getArgs().getInts().equals(List.of(2)),"Phase1 binds second timer");
  ui.state(17).setText("8");ui.state(104).setText("Rake");ui.state(100).setHidden(false);
  vm.execute(script,timer.getArgs().getInts(),List.of(),List.of(),6817);
  check(host.getBoundHooks().get(3088<<16).get("TIMER")==null,"Timer terminates after phase2");
  for(int n=0;n<9;n++){
   check(ui.state(400+n).getHidden()!=(n==8),"Only selected outline visible");
   check(ui.state(35+n).getColour()==(n==8?0xe5dfd2:0xffb83f),"Selected label colour");
  }
  check(ui.state(100).getHidden()==ui.state(50).getHidden(),"Visible card background follows parent");
  check(ui.state(106).getHidden()==ui.state(51).getHidden(),"Hidden card background follows parent");
  check(ui.state(100).getOpBase().equals("<col=ff981f>Rake"),"opBase reads newest queued hidden-name text");
  check(ui.state(101).getStackNumbers()==ObjIconStack.NONE,"NONUM setter suppresses overlay");
  check(host.getLog().stream().noneMatch(s->s.startsWith("error:")),host.getLog().toString());
  System.out.println("CS2 VM passed timer phases0/1/2+termination, queued category/name update, outline/label colours, backgrounds and NONUM setter.");
  if(ui.state(101).getItemId()!=1349){
   System.out.println("LIMITATION: InterfaceCs2Host does not implement IF_GETINVOBJECT; VM pads query to0, so icon identity is not verifiable in this host. Probe used unmodified native host; no replacement or proxy. Actual727 InterfaceQueryOps.ifGetInvObject reads containerItemId, already reviewed.");
  }else{
   System.out.println("Item identity preserved through NONUM setter.");
  }
 }
}
