package dynamics;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.world.level.block.Blocks.*;
import static dynamics.Dynamics.*;

/** Only air is eligible for the stage. Cleanup is limited to the exact blocks placed during this session. */
final class Scene {
    private ServerLevel level;
    private BlockPos origin;
    private String type;
    private final Map<BlockPos,BlockState> plan=new LinkedHashMap<>(),owned=new HashMap<>();
    private final ArrayDeque<BlockPos> sequence=new ArrayDeque<>();
    private double time;
    private int removed;
    private boolean running;
    private static Block block(String name){
        return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name));
    }
    boolean owns(ServerLevel l,BlockPos p){return l==level && owned.containsKey(p);}
    String status(){return origin==null?"无舞台":type+" "+removed+"/"+count()+" @ "+origin.toShortString();}
    int count(){return (int)plan.keySet().stream().filter(p->p.getY()>=origin.getY()).count();}
    void stop(){sequence.clear();running=false;}
    void forget(){stop();origin=null;level=null;plan.clear();owned.clear();}
    private boolean valid(BlockPos p){return level.isInsideBuildHeight(p) && level.hasChunkAt(p) && level.getWorldBorder().isWithinBounds(p);}
    private void put(int x,int y,int z,Block b){plan.put(origin.offset(x,y,z),b.defaultBlockState());}
    String command(ServerPlayer p,String op){
        if(origin!=null && (p.level()!=level || plan.keySet().stream().anyMatch(q->!valid(q))))
            return "失败，请回到原舞台附近 "+origin.toShortString();
        if(op.startsWith("demo ")){
            if(origin!=null)return "失败，请先 /dynamics clear 清理原舞台，或 reset 重建";
            type=op.substring(5); level=p.level();
            int dist=switch(type){case "small"->15;case "medium"->25;default->34;};
            origin=p.blockPosition().relative(p.getDirection(),dist);
            if(!near(level,Vec3.atCenterOf(origin))){forget();return "失败，当前计算距离偏小，请使用 balanced 或 cinema";}
            design();
            for(var q:plan.keySet())if(!valid(q)||!level.getBlockState(q).isAir()){
                forget();return "失败，舞台空间被占用或未加载。请在空旷处向上飞，再面朝水平方向重试";
            }
        }else if(origin==null)return "失败，请先 /dynamics demo small、medium 或 large";
        if(op.equals("clear")){
            stop();
            for(var e:owned.entrySet())if(level.getBlockState(e.getKey())==e.getValue())
                level.setBlock(e.getKey(),AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
            forget();Effects.reset=true;return "舞台已清理";
        }
        if(op.equals("drop")){
            if(running || removed>0)return "失败，请先 reset";
            if(!near(level,Vec3.atCenterOf(origin)))return "失败，请靠近舞台或调高计算距离";
            for(var e:plan.entrySet())if(level.getBlockState(e.getKey())!=e.getValue())return "失败，舞台已改变，请 reset";
            var cells=new LinkedHashSet<BlockPos>();
            var roots=new HashSet<BlockPos>();
            for(var q:plan.keySet())if(q.getY()>=origin.getY()){
                cells.add(q); if(q.getY()==origin.getY())roots.add(q);
            }
            // Script the cuts, then traverse the formerly supported structure in fracture-front order.
            var connected=Solver.supported(cells,roots,64);
            if(connected.size()!=cells.size())return "失败，舞台存在未连接的方块";
            var order=new ArrayList<>(connected);
            order.sort(Comparator.comparingDouble(this::arrival));
            sequence.addAll(order);running=true;time=0;
            System.out.println("[Dynamics] start "+type+" cells="+cells.size()+" supports="+roots.size()+" at "+origin);
            return "起爆 · "+type+" "+cells.size();
        }
        for(var e:plan.entrySet()){
            var now=level.getBlockState(e.getKey());
            if(!now.isAir() && now!=owned.get(e.getKey()))return "失败，舞台有外来方块，已保留";
        }
        stop();removed=0;Effects.reset=true;
        for(var e:plan.entrySet()){
            var q=e.getKey();
            if(level.getBlockState(q).isAir() && level.setBlock(q,e.getValue(),Block.UPDATE_CLIENTS))owned.put(q,e.getValue());
        }
        return "舞台就绪 · "+status()+"，执行 /dynamics drop";
    }
    private double arrival(BlockPos q){
        int x=q.getX()-origin.getX(), y=q.getY()-origin.getY(), z=q.getZ()-origin.getZ();
        double noise=Math.floorMod(q.asLong()*7919L+z*31L+x*7L,113)*.027;
        return switch(type){
            case "medium" -> (x+15)*1.16+y*.84+noise;
            case "large" -> y*1.38+(x+4)*.57+z*.17+noise;
            default -> y*1.61+Math.abs(x)*.6+noise;
        };
    }
    void tick(){
        if(!running || !near(level,Vec3.atCenterOf(origin)))return;
        int budget=cfg.changes();
        double end=time+speed;
        if(time==0)Effects.wave(level,Vec3.atCenterOf(origin.offset(type.equals("medium")?-13:0,1,0)),1.15);
        if(type.equals("medium")){
            if(time<18 && end>=18)Effects.wave(level,Vec3.atCenterOf(origin.above(2)),1.25);
            if(time<32 && end>=32)Effects.wave(level,Vec3.atCenterOf(origin.offset(12,2,0)),1.15);
        }else if(type.equals("large") && time<19 && end>=19)
            Effects.wave(level,Vec3.atCenterOf(origin.offset(0,11,-3)),1.35);
        time=end;
        while(budget-->0 && !sequence.isEmpty() && arrival(sequence.getFirst())<=time){
            var p=sequence.removeFirst();
            var state=owned.get(p);
            if(!valid(p) || state==null || level.getBlockState(p)!=state)continue;
            if(!level.setBlock(p,AIR.defaultBlockState(),Block.UPDATE_CLIENTS))continue;
            removed++; owned.remove(p);
            int x=p.getX()-origin.getX(),y=p.getY()-origin.getY(),z=p.getZ()-origin.getZ();
            boolean bridge=type.equals("medium"),tower=type.equals("large");
            double outward=y<4?.115:.026;
            double vx=(bridge?.079:tower?y*.009:0)+outward*(bridge?Math.sin(x):x);
            Vec3 kick=new Vec3(vx,y<4?.23:.018,z*outward+(tower?-.085:0));
            Effects.emit(level,Vec3.atCenterOf(p),state,Effects.Kind.FALL,kick,1);
            if(y<4 && removed%6==1)Effects.emit(level,Vec3.atCenterOf(p),state,Effects.Kind.BLAST,kick.scale(1.8),1);
        }
        if(sequence.isEmpty()){running=false;System.out.println("[Dynamics] done "+status());}
    }
    private void design(){
        boolean bridge=type.equals("medium");
        int a=bridge?17:type.equals("small")?6:9,b=bridge?4:a;
        for(int x=-a;x<=a;x++)for(int z=-b;z<=b;z++){
            boolean edge=Math.abs(x)==a || Math.abs(z)==b;
            put(x,-1,z,edge?(Math.floorMod(x+z,5)==0?SEA_LANTERN:DEEPSLATE_TILES):
                Math.abs(x)==a-1 || Math.abs(z)==b-1?CHISELED_STONE_BRICKS:POLISHED_ANDESITE);
        }
        if(bridge)viaduct();else if(type.equals("small"))pavilion();else tower();
    }
    private void pavilion(){
        for(int x:new int[]{-2,2})for(int z:new int[]{-2,2})
            for(int y=0;y<=4;y++)put(x,y,z,y==0?DEEPSLATE_TILES:y==4?GOLD_BLOCK:RED_NETHER_BRICKS);
        for(int y=5;y<=8;y++){
            int a=8-y;
            for(int x=-a;x<=a;x++)for(int z=-a;z<=a;z++){
                int r=Math.max(Math.abs(x),Math.abs(z));
                if(r==a || r==a-1)put(x,y,z,y==8?GOLD_BLOCK:DARK_PRISMARINE);
                if(y==5 && Math.abs(x)==a && Math.abs(z)==a)put(x,6,z,GOLD_BLOCK);
            }
        }
        for(int i=-2;i<=2;i++)for(int d:new int[]{-2,2}){
            put(i,4,d,Math.abs(i)==2?GOLD_BLOCK:RED_NETHER_BRICKS);
            put(d,4,i,Math.abs(i)==2?GOLD_BLOCK:RED_NETHER_BRICKS);
        }
        put(0,7,0,OCHRE_FROGLIGHT);put(0,9,0,OCHRE_FROGLIGHT);
    }
    private void viaduct(){
        for(int x=-15;x<=15;x++){
            int d=Math.min(Math.abs(x),Math.abs(Math.abs(x)-13));
            for(int z=-2;z<=2;z++)put(x,7,z,Math.abs(z)==2?SMOOTH_QUARTZ:DEEPSLATE_TILES);
            for(int z:new int[]{-2,2}){
                for(int y=0;y<7;y++)if(d<=1 || y>=Math.min(6,d+1))
                    put(x,y,z,y==0 || y==6?CHISELED_STONE_BRICKS:STONE_BRICKS);
                if(x%3==0)put(x,8,z,CHISELED_STONE_BRICKS);
                put(x,9,z,x%6==0?OCHRE_FROGLIGHT:RED_NETHER_BRICKS);
                if(Math.abs(x)==13)for(int y=8;y<=13;y++)put(x,y,z,y==13?GOLD_BLOCK:y==12?OCHRE_FROGLIGHT:QUARTZ_PILLAR);
            }
        }
    }
    private void tower(){
        var glass=block("light_blue_stained_glass");
        var blue=block("cyan_concrete");
        for(int y=0;y<=28;y++){
            int a=y>=24?3:4;
            for(int x=-a;x<=a;x++)for(int z=-a;z<=a;z++){
                int u=Math.abs(x),v=Math.abs(z);
                if(Math.max(u,v)!=a)continue;
                int column=Math.min(u,v);
                Block material=column==a || column==0?QUARTZ_PILLAR:y%4==0?SMOOTH_QUARTZ:
                        y%4==3?blue:(y%8==1 && column==2?OCHRE_FROGLIGHT:glass);
                if(y==0 || y==24 || y==28)material=DEEPSLATE_TILES;
                put(x,y,z,material);
            }
        }
        for(int y:new int[]{23,28}){
            int a=y==23?4:3;
            for(int x=-a;x<=a;x++)for(int z=-a;z<=a;z++)
                put(x,y,z,Math.max(Math.abs(x),Math.abs(z))==a?SEA_LANTERN:DEEPSLATE_TILES);
        }
        for(int y=29;y<=34;y++)put(0,y,0,y==34?OCHRE_FROGLIGHT:IRON_BLOCK);
    }
}
