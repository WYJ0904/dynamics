package dynamics;

import com.mojang.math.Transformation;
import dynamics.mixin.*;
import java.util.*;
import java.util.concurrent.ArrayBlockingQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static dynamics.Dynamics.*;

public final class Effects {
    enum Kind {CHIP,BLAST,FALL,WAVE}
    record Hit(ResourceKey<Level> world,Vec3 pos,BlockState state,Kind kind,Vec3 push,double power){}
    private static final ArrayBlockingQueue<Hit> queue=new ArrayBlockingQueue<>(512);
    private static final ArrayList<Body> bodies=new ArrayList<>();
    private static final ArrayList<Ring> rings=new ArrayList<>();
    private static final Random rng=new Random();
    private static ClientLevel current;
    private static int soundDelay,dustLeft,id=-100000;
    public static volatile float shake;
    public static volatile int active;
    static volatile boolean reset;

    static void emit(ServerLevel l,Vec3 p,BlockState b,Kind k,Vec3 push,double force){
        if(enabled)queue.offer(new Hit(l.dimension(),p,b,k,push,force));
    }
    static void wave(ServerLevel l,Vec3 p,double amp){emit(l,p,null,Kind.WAVE,Vec3.ZERO,amp);}
    private static double rand(){return rng.nextDouble()*2-1;}
    private static void tremor(Vec3 p,double a){
        var player=Minecraft.getInstance().player;
        if(player!=null)shake=Math.max(shake,(float)(Math.min(1.6,a*cfg.shake()/(1+player.distanceToSqr(p)/900))));
    }
    static void tick(Minecraft m){
        if(current!=m.level || reset || !enabled || m.player==null){
            for(var b:bodies)b.release();
            bodies.clear(); rings.clear(); queue.clear(); current=m.level;
            shake=0;active=0;reset=false;return;
        }
        if(m.isPaused())return;
        shake*=.81f; soundDelay--; dustLeft=Math.min(54,8+cfg.debris()*3);
        var l=m.level; double dt=speed;
        int radius=cfg.radius();
        for(int i=0;i<96;i++){
            var hit=queue.poll(); if(hit==null)break;
            if(hit.world!=l.dimension() || m.player.distanceToSqr(hit.pos)>radius*radius)continue;
            if(hit.kind==Kind.WAVE){
                if(rings.size()<6)rings.add(new Ring(hit.pos,hit.power));
                continue;
            }
            int n=hit.kind==Kind.CHIP?cfg.debris():1;
            if(hit.kind==Kind.FALL && rng.nextInt(4)==0)dust(hit.pos,2);
            for(int j=0;j<n;j++){
                if(bodies.size()>=cfg.cap()){
                    if(hit.kind!=Kind.FALL || rng.nextInt(3)!=0)break;
                    bodies.removeFirst().release();
                }
                bodies.add(new Body(hit));
            }
        }
        rings.removeIf(r->r.advance(dt));
        for(int i=bodies.size()-1;i>=0;i--){
            var b=bodies.get(i);
            if(i>=cfg.cap() || b.entity.isRemoved() || m.player.distanceToSqr(b.entity)>radius*radius*1.44 || b.advance(dt)){
                b.release();bodies.remove(i);
            }
        }
        active=bodies.size();
    }
    private static void dust(Vec3 v,int n){
        for(int i=0;i<n && dustLeft>0;i++,dustLeft--){
            current.addParticle(i%3==0?ParticleTypes.POOF:ParticleTypes.CLOUD,true,false,
                v.x+rand()*.45,v.y+.18,v.z+rand()*.45,rand()*.075,.045+rng.nextDouble()*.075,rand()*.075);
        }
    }
    private static final class Ring {
        final Vec3 center; final double power; double age,next;
        Ring(Vec3 p,double amp){
            center=p;power=amp;
            tremor(p,2*amp);
            current.playLocalSound(p.x,p.y,p.z,SoundEvents.GENERIC_EXPLODE.value(),SoundSource.BLOCKS,4,.68f,false);
            current.addParticle(ParticleTypes.EXPLOSION,true,false,p.x,p.y,p.z,0,0,0);
            for(int j=0;j<28;j++)current.addParticle(ParticleTypes.ELECTRIC_SPARK,true,false,p.x,p.y,p.z,rand()*.8,rng.nextDouble()*.65,rand()*.8);
        }
        boolean advance(double dt){
            age+=dt;
            if(age>=next){
                next+=1;
                double r=(1-Math.exp(-age*.15))*power*12;
                int n=Math.min(64,16+cfg.debris()*3);
                for(int i=0;i<n;i++){
                    double a=i*2*Math.PI/n+age*.06, x=Math.sin(a), z=Math.cos(a);
                    current.addParticle(i%3==0?ParticleTypes.CLOUD:ParticleTypes.CRIT,true,false,
                        center.x+x*r,center.y+Math.sin(a*3)*.11+age*.038,center.z+z*r,x*.12,.015,z*.12);
                }
            }
            return age>10;
        }
    }
    private static final class Body {
        final Display.BlockDisplay entity;
        final BlockState state;
        final BlockPos source;
        final float size;
        final Vector3f axis;
        final double ttl;
        double x,y,z,vx,vy,vz,spin,age,angle;
        boolean rest;
        Body(Hit hit){
            state=hit.state;
            source=BlockPos.containing(hit.pos);
            boolean big=hit.kind==Kind.FALL;
            size=(float)(big?.88+rand()*.115:hit.kind==Kind.BLAST?.45+rand()*.22:.185+rand()*.095);
            x=hit.pos.x; y=hit.pos.y; z=hit.pos.z;
            if(!big){x+=rand()*.24;y+=rand()*.24;z+=rand()*.24;}
            double f=cfg.force()*hit.power;
            double scatter=big?.085:.235;
            vx=(hit.push.x+rand()*scatter)*f;
            vz=(hit.push.z+rand()*scatter)*f;
            vy=(hit.push.y+(big?.015:.265)+rand()*.1)*f;
            ttl=big?62+rand()*12:29+rand()*9;
            spin=(big?.11:.32)*(.45+rng.nextDouble())*f;
            axis=new Vector3f((float)rand(),.37f,(float)rand()).normalize();
            entity=new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY,current);
            entity.setId(id--);
            entity.noPhysics=true;
            ((BlockAccess)entity).dynamics$material(state);
            ((DisplayAccess)entity).dynamics$range(2);
            entity.setPos(x,y,z);entity.setOldPosAndRot();
            pose();
            current.addEntity(entity);
        }
        void pose(){
            float scale=size*(float)Math.min(1,(ttl-age)/9);
            var rot=new Quaternionf().rotationAxis((float)angle,axis);
            var offset=rot.transform(new Vector3f(-scale/2));
            ((DisplayAccess)entity).dynamics$pose(new Transformation(offset,rot,new Vector3f(scale),null));
        }
        void release(){
            if(current!=null && current.getEntity(entity.getId())==entity)
                current.removeEntity(entity.getId(),Entity.RemovalReason.DISCARDED);
        }
        boolean blocked(double a,double b,double c){
            var p=BlockPos.containing(a,b,c);
            // A mesh update may arrive after its fracture event. Never collide with our own stale voxel.
            if(age<4 && p.equals(source))return false;
            if(!current.hasChunkAt(p))return true;
            var state=current.getBlockState(p);
            return !state.isAir() && !state.getCollisionShape(current,p).isEmpty();
        }
        boolean advance(double dt){
            age+=dt;
            if(age>=ttl || y<current.getMinY())return true;
            double radius=size*.43;
            // A later wave may remove the ledge under a sleeping piece.
            if(rest && blocked(x,y-radius-.14,z)){if(ttl-age<10)pose();return false;}
            rest=false;
            vy=Math.max(-1.6,vy-.055*dt);
            int steps=(int)Math.ceil(Math.max(1,dt*Math.max(Math.abs(vy),Math.max(Math.abs(vx),Math.abs(vz)))/.38));
            double sub=dt/steps;
            for(int i=0;i<steps && !rest;i++){
                if(blocked(x+vx*sub+Math.copySign(radius,vx),y,z))vx*=-.43;else x+=vx*sub;
                if(blocked(x,y,z+vz*sub+Math.copySign(radius,vz)))vz*=-.43;else z+=vz*sub;
                if(blocked(x,y+vy*sub+Math.copySign(radius,vy),z)){
                    if(vy<-.26){
                        var v=new Vec3(x,y,z);
                        dust(v,size>.6?5:1);
                        if(size>.6)tremor(v,.57);
                        if(soundDelay<=0){
                            soundDelay=3;
                            state.getSounds(current).breakSound().ifPresent(s->current.playLocalSound(x,y,z,s.value(),
                                SoundSource.BLOCKS,size>.6?3.15f:.32f,size>.6?.68f:1.25f,false));
                        }
                    }
                    if(vy<0 && vy>-.115 && Math.abs(vx)+Math.abs(vz)<.12)rest=true;
                    vy*=-.335;vx*=.69;vz*=.69;spin*=.72;
                }else y+=vy*sub;
            }
            angle+=spin*dt;
            entity.setPos(x,y,z);pose();
            return false;
        }
    }
}

