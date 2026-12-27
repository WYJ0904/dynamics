package dynamics.mixin;
import dynamics.Effects;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class Shake {
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Inject(method="alignWithEntity", at=@At("TAIL"))
    private void dynamics$impulse(float partial, CallbackInfo ci){
        float a=Effects.shake;
        if(a<0.01f)return;
        Camera c=(Camera)(Object)this;
        double t=System.nanoTime()*1e-9;
        setRotation(c.yRot()+a*(float)Math.sin(t*43)*.58f,c.xRot()+a*(float)Math.sin(t*55));
    }
}
