package dynamics;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import static dynamics.Dynamics.*;

/** One support search per tick, bounded work lists. The solver never calls a break or blast recursively. */
final class Solver {
    record Check(ServerLevel level,Map<BlockPos,BlockState> removed){}
    record Fall(ServerLevel level,BlockPos pos,BlockState state){}
    private final Queue<Check> checks=new ArrayDeque<>();
    private final Queue<Fall> falls=new ArrayDeque<>();
    private final Set<Block> materials=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Direction[] DIR=Direction.values();
    static boolean material(BlockState state){
        if(state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty())return false;
        if(solver.materials.isEmpty()){
            for(Block b:BuiltInRegistries.BLOCK){
                var id=BuiltInRegistries.BLOCK.getKey(b);
                if(id.getNamespace().equals("minecraft") && id.getPath().matches(
                    ".*_planks|.*_concrete|.*_stained_glass|glass|bricks|stone_bricks|cracked_stone_bricks|deepslate_bricks|deepslate_tiles|polished_blackstone_bricks|quartz_block|quartz_pillar|smooth_quartz|cut_copper|oxidized_cut_copper|waxed_oxidized_cut_copper|copper_block|gold_block|iron_block|sea_lantern|ochre_froglight|dark_prismarine|red_nether_bricks|chiseled_stone_bricks|nether_bricks"))
                    solver.materials.add(b);
            }
        }
        return solver.materials.contains(state.getBlock());
    }
    int size(){return falls.size()+checks.size();}
    void clear(){falls.clear();checks.clear();}
    void check(ServerLevel level,Map<BlockPos,BlockState> removed){
        if(checks.size()<8)checks.add(new Check(level,removed));
    }

    // A vertical member transfers load upwards for free. A beam spends one span unit per lateral step.
    // Descending hangers also cost one. Multi-source 0-1 BFS handles alternative supports.
    static Set<BlockPos> supported(Set<BlockPos> cells,Set<BlockPos> bases,int span){
        var dist=new HashMap<BlockPos,Integer>();
        var todo=new ArrayDeque<BlockPos>();
        for(var p:bases)if(cells.contains(p)){dist.put(p,0);todo.add(p);}
        while(!todo.isEmpty()){
            var p=todo.removeFirst();
            for(var d:DIR){
                var q=p.relative(d);
                int cost=dist.get(p)+(d==Direction.UP?0:1);
                if(cost>span || !cells.contains(q) || dist.getOrDefault(q,Integer.MAX_VALUE)<=cost)continue;
                dist.put(q,cost);
                if(d==Direction.UP)todo.addFirst(q);else todo.addLast(q);
            }
        }
        return dist.keySet();
    }
    private void search(Check job){
        var level=job.level;
        for(var p:job.removed.keySet())if(!level.hasChunkAt(p) || !level.getBlockState(p).isAir())return;
        var nodes=new HashMap<>(job.removed);
        var todo=new ArrayDeque<>(nodes.keySet());
        var bases=new HashSet<BlockPos>();
        while(!todo.isEmpty()){
            var p=todo.remove();
            if(!near(level,Vec3.atCenterOf(p)) || scene.owns(level,p))return;
            for(var d:DIR){
                var q=p.relative(d);
                if(nodes.containsKey(q))continue;
                if(!level.hasChunkAt(q))return;
                var state=level.getBlockState(q);
                if(material(state)){
                    if(nodes.size()>=cfg.scan() || scene.owns(level,q))return;
                    nodes.put(q,state); todo.add(q);
                }else if(d==Direction.DOWN && !state.isAir() && !state.getCollisionShape(level,q).isEmpty())bases.add(p);
            }
        }
        int span=cfg.span();
        var lost=supported(nodes.keySet(),bases,span);
        nodes.keySet().removeAll(job.removed.keySet());
        lost.retainAll(nodes.keySet());
        lost.removeAll(supported(nodes.keySet(),bases,span));
        if(lost.isEmpty() || falls.size()+lost.size()>cfg.scan())return;
        lost.stream().sorted(Comparator.comparingInt(BlockPos::getY)).forEach(p->falls.add(new Fall(level,p,nodes.get(p))));
        System.out.println("[Dynamics] support lost="+lost.size()+" inspected="+nodes.size());
    }
    private double remainder;
    void tick(){
        if(!checks.isEmpty())search(checks.remove());
        remainder+=cfg.changes()*speed;
        int budget=(int)remainder; remainder-=budget;
        while(budget-->0 && !falls.isEmpty()){
            Fall f=falls.remove();
            var l=f.level; var p=f.pos;
            if(!near(l,Vec3.atCenterOf(p)) || !l.hasChunkAt(p) || l.getBlockState(p)!=f.state || scene.owns(l,p))continue;
            // Settle atomically in the same column. Do not remove blocks over void, liquids or occupied cells.
            var dst=p;
            for(int i=0;i<40 && l.isInsideBuildHeight(dst.below()) && l.getBlockState(dst.below()).isAir();i++)dst=dst.below();
            if(dst.equals(p) || l.getBlockState(dst.below()).getCollisionShape(l,dst.below()).isEmpty()
                || !l.getEntities(null,new AABB(dst)).isEmpty())continue;
            if(!l.setBlock(p,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL))continue;
            if(!l.getBlockState(dst).isAir() || !l.setBlock(dst,f.state,Block.UPDATE_ALL)){
                if(l.getBlockState(p).isAir())l.setBlock(p,f.state,Block.UPDATE_ALL);
                continue;
            }
            Effects.emit(l,Vec3.atCenterOf(p),f.state,Effects.Kind.FALL,Vec3.ZERO,1);
        }
    }
}

