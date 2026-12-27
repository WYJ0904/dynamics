package lab;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.util.concurrent.*;
import net.minecraft.client.*;
import net.minecraft.world.entity.Display;

public class Take {
    static volatile Take active;
    final String name;
    final boolean video;
    final int duration,lead;
    final PrintWriter stats;
    final ArrayBlockingQueue<NativeImage> queue=new ArrayBlockingQueue<>(12);
    long start=System.nanoTime();
    int index, pending;
    volatile boolean done;
    boolean fired;
    public static volatile double progress=-1;
    public static double cx,cy,cz,arc,zoom,tilt;
    public Take(String[] args)throws Exception{
        name=args[1];video=args[0].equals("movie");duration=Integer.parseInt(args[2]);lead=Integer.parseInt(args[3]);
        if(video){
            cx=Double.parseDouble(args[4]);cy=Double.parseDouble(args[5]);cz=Double.parseDouble(args[6]);
            arc=Double.parseDouble(args[7]);zoom=Double.parseDouble(args[8]);tilt=Double.parseDouble(args[9]);
            Thread.ofPlatform().start(()->{
                try(var out=FileChannel.open(Path.of(name+".rgba"),StandardOpenOption.WRITE,StandardOpenOption.CREATE_NEW)){
                    while(!done || !queue.isEmpty()){
                        var frame=queue.poll(100,TimeUnit.MILLISECONDS);
                        if(frame!=null)try(frame){
                            var bytes=frame.getPixelBytes();
                            while(bytes.hasRemaining())out.write(bytes);
                        }
                    }
                    System.out.println("LAB saved "+name);
                }catch(Exception ex){ex.printStackTrace();}
            });
        }
        stats=new PrintWriter(name+".csv");
        stats.println("elapsed_ns,frame,entities,displays,heap_MiB,game_fps,audio_bytes");
        active=this;start=System.nanoTime();
    }
    void render(){
        var m=Minecraft.getInstance();
        long nanos=System.nanoTime()-start;
        double ms=nanos*1e-6;
        if(ms>=duration){
            progress=-1;
            if(pending==0){
                done=true;active=null;stats.close();System.out.println("LAB end "+name+" frames="+index);
            }
            return;
        }
        if(lead>=0 && ms>=lead && !fired){
            fired=true;
            var server=m.getSingleplayerServer();
            server.execute(()->server.getCommands().performPrefixedCommand(server.getPlayerList().getPlayers().getFirst().createCommandSourceStack(),"dynamics drop"));
        }
        if(video)progress=ms/duration;
        int frame=-1;
        if(video && ms*30>=index*1000 && pending<6 && queue.remainingCapacity()>pending){
            frame=index++;
            pending++;
            Screenshot.takeScreenshot(m.gameRenderer.mainRenderTarget(),im->{
                if(!queue.offer(im)){im.close();System.err.println("LAB frame queue full");}
                pending--;
            });
        }
        int displays=0;
        for(var e:m.level.entitiesForRendering())if(e instanceof Display.BlockDisplay && e.getId()<0)displays++;
        var rt=Runtime.getRuntime();
        stats.println(nanos+","+frame+","+m.level.getEntityCount()+","+displays+","+((rt.totalMemory()-rt.freeMemory())>>20)+","+m.getFps()+","+new File("stage.wav").length());
    }
}
