package dynamics;

import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.commands.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.commands.Commands.literal;

public class Dynamics implements ClientModInitializer {
    static volatile Settings cfg;
    static volatile boolean enabled=true;
    static volatile double speed=1;
    static final Solver solver=new Solver();
    static final Scene scene=new Scene();
    private static int explosions;
    public void onInitializeClient(){
        cfg=Settings.load();
        ClientTickEvents.END_CLIENT_TICK.register(Effects::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server->{
            solver.clear(); scene.forget(); speed=1; enabled=true; cfg=Settings.load();
        });
        PlayerBlockBreakEvents.AFTER.register((world,player,pos,state,be)->{
            if(enabled && world instanceof ServerLevel level && near(level,Vec3.atCenterOf(pos))){
                Effects.emit(level,Vec3.atCenterOf(pos),state,Effects.Kind.CHIP,Vec3.ZERO,1);
                if(Solver.material(state))solver.check(level,Map.of(pos.immutable(),state));
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server->{
            explosions=0;
            if(!enabled)return;
            scene.tick();
            solver.tick();
        });
        CommandRegistrationCallback.EVENT.register((dispatcher,context,env)->{
            var root=literal("dynamics").requires(Commands.hasPermission(new net.minecraft.server.permissions.PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)));
            for(String action:List.of("on","off","status","reload","drop","reset","clear","wave"))
                root.then(literal(action).executes(c->run(c.getSource(),action)));
            for(String group:List.of("demo","preset","slow")){
                var sub=literal(group);
                for(String arg:switch(group){
                    case "demo" -> List.of("small","medium","large");
                    case "preset" -> List.of("lite","balanced","cinema");
                    default -> List.of("off","half","quarter");
                })sub.then(literal(arg).executes(c->run(c.getSource(),group+" "+arg)));
                root.then(sub);
            }
            dispatcher.register(root.executes(c->run(c.getSource(),"status")));
        });
    }
    static boolean near(ServerLevel level,Vec3 p){
        int r=cfg.radius();
        for(var player:level.players())if(player.distanceToSqr(p)<r*r)return true;
        return false;
    }
    public static Map<BlockPos,BlockState> capture(ServerExplosion x,List<BlockPos> positions){
        if(!enabled || explosions>=4 || !near(x.level(),x.center()))return null;
        explosions++;
        var map=new LinkedHashMap<BlockPos,BlockState>();
        int count=0;
        for(var p:positions){
            if(++count>1800 || map.size()>=256)break;
            if(!x.level().hasChunkAt(p))continue;
            var state=x.level().getBlockState(p);
            if(!state.isAir() && !state.hasBlockEntity() && state.getFluidState().isEmpty())map.put(p.immutable(),state);
        }
        return map;
    }
    public static void explosion(ServerExplosion x,Map<BlockPos,BlockState> before){
        ServerLevel level=x.level();
        Effects.wave(level,x.center(),Math.clamp(x.radius()/4,.4,2));
        before.entrySet().removeIf(e->!level.getBlockState(e.getKey()).isAir());
        int left=cfg.debris()*3;
        for(var e:before.entrySet()){
            if(left--<=0)break;
            var center=Vec3.atCenterOf(e.getKey());
            Effects.emit(level,center,e.getValue(),Effects.Kind.BLAST,center.subtract(x.center()).normalize().scale(.55),1);
        }
        before.entrySet().removeIf(e->!Solver.material(e.getValue()));
        if(!before.isEmpty())solver.check(level,before);
    }
    private int run(CommandSourceStack source,String op){
        var player=source.getPlayer();
        if(player==null)return 0;
        String result=switch(op){
            case "on" -> { enabled=true; yield "物理已开启"; }
            case "off" -> { enabled=false;solver.clear();scene.stop();Effects.reset=true;yield "物理已关闭，已取消待处理任务"; }
            case "reload" -> {cfg=Settings.load();yield "配置已读取"; }
            case "slow half","slow quarter","slow off" -> {
                speed=op.endsWith("half")?.5:op.endsWith("quarter")?.25:1;
                yield "物理速度 ×"+speed;
            }
            case "wave" -> {
                if(enabled)Effects.wave(player.level(),player.position().add(player.getLookAngle().scale(6)),1);
                yield enabled?"冲击波":"请先开启物理";
            }
            case "status" -> "物理 "+enabled+" ×"+speed+" | 碎片 "+Effects.active+"/"+cfg.cap()+" | 待处理 "+solver.size()+" | "+scene.status();
            default -> {
                if(op.startsWith("preset ")){cfg=Settings.preset(op.substring(7));yield "已应用 "+op;}
                if(!enabled && !op.equals("clear"))yield "请先开启物理";
                yield scene.command(player,op);
            }
        };
        source.sendSuccess(()->Component.literal("Dynamics · "+result),false);
        return result.startsWith("失败")?0:1;
    }
}


