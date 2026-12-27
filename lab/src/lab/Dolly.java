package lab.mixin;
import lab.Take;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=Camera.class,priority=1100)
abstract class Dolly {
    @Shadow protected abstract void setPosition(double x,double y,double z);
    @Shadow protected abstract void setRotation(float yaw,float pitch);
    @Inject(method="alignWithEntity",at=@At("TAIL"))
    private void lab$move(float partial,CallbackInfo ci){
        double t=Take.progress;if(t<0)return;
        Camera c=(Camera)(Object)this;
        var p=c.position();double a=Take.arc*t;
        double dx=p.x-Take.cx,dz=p.z-Take.cz;
        double x=(dx*Math.cos(a)-dz*Math.sin(a))*(1-Take.zoom*t);
        double z=(dz*Math.cos(a)+dx*Math.sin(a))*(1-Take.zoom*t);
        double y=p.y+Take.tilt*t;
        double target=Take.cy-(Take.cy-65)*Math.max(0,Math.min(1,(t-.38)*2.15))*.78;
        setPosition(x+Take.cx,y,z+Take.cz);
        setRotation((float)Math.toDegrees(Math.atan2(x,-z)),(float)Math.toDegrees(Math.atan2(y-target,Math.hypot(x,z))));
    }
}
