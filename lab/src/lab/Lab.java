package lab;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.Difficulty;

public class Lab implements ClientModInitializer {
 static boolean opened,ready;
 static int ticks;
 static volatile boolean shot;
 static String label;
 public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(Lab::tick);}
 static void tick(Minecraft m){
  if(!opened && m.gui.screen() instanceof TitleScreen t && m.gui.overlay()==null){
   opened=true;
   var f=m.createWorldOpenFlows();
   if(Files.exists(Path.of("saves/Stage/level.dat"))) f.openWorld("Stage",()->{});
   else f.createFreshLevel("Stage",new LevelSettings("Stage",GameType.CREATIVE,
    new LevelSettings.DifficultySettings(Difficulty.PEACEFUL,false,false),true,WorldDataConfiguration.DEFAULT),
    new WorldOptions(19750313L,false,false),WorldPresets::createNormalWorldDimensions,t);
  }
  if(m.player==null || m.getSingleplayerServer()==null)return;
  if(++ticks%40==0)System.out.println("LAB fps="+m.getFps()+" screen="+m.gui.screen()+" pos="+m.player.position());
  if(ticks<50)return;
  if(!ready){ready=true;if(!m.gui.hud.isHidden())m.gui.hud.toggle();}
  var p=Path.of("action");
  if(ticks%4!=0||!Files.exists(p))return;
  try{
   var lines=Files.readAllLines(p); Files.delete(p);
   for(var line:lines){
    if(line.equals("quit")){m.disconnectWithSavingScreen();m.stop();return;}
    if(line.startsWith("shot ")){label=line.substring(5);shot=true;continue;}
    if(line.equals("resume")){m.gui.setScreen(null);continue;}
    if(line.startsWith("movie ")||line.startsWith("bench ")){new Take(line.split(" "));continue;}
    if(line.equals("collect")){System.gc();continue;}
    if(line.equals("mine")){var srv=m.getSingleplayerServer();srv.execute(()->{var pl=srv.getPlayerList().getPlayers().getFirst();System.out.println("LAB mine "+pl.gameMode.destroyBlock(pl.blockPosition().south(3)));});continue;}
    if(line.isBlank())continue;
    var server=m.getSingleplayerServer();
    server.execute(()->{
     var player=server.getPlayerList().getPlayers().getFirst();
     server.getCommands().performPrefixedCommand(player.createCommandSourceStack(),line);
    });
   }
  }catch(Exception e){e.printStackTrace();}
 }
 public static void frame(){
  if(Take.active!=null)Take.active.render();
  if(shot){
   shot=false;String name=label;
   Screenshot.takeScreenshot(Minecraft.getInstance().gameRenderer.mainRenderTarget(),im->{
    try(im){im.writeToFile(Path.of(name+".png"));}catch(Exception e){e.printStackTrace();}
   });
  }
 }
}

