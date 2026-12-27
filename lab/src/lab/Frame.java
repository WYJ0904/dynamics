package lab.mixin; import lab.Lab;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(GameRenderer.class)
abstract class Frame {
 @Inject(method="render",at=@At("TAIL"))
 private void frame(CallbackInfo ci){ Lab.frame(); }
}
