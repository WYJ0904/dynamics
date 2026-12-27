package dynamics.mixin;
import dynamics.Dynamics;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerExplosion.class)
abstract class Blast {
    @Unique private Map<BlockPos,BlockState> dynamics$before;
    @Inject(method="interactWithBlocks",at=@At("HEAD"))
    private void dynamics$capture(List<BlockPos> blocks, CallbackInfo ci){
        dynamics$before=Dynamics.capture((ServerExplosion)(Object)this,blocks);
    }
    @Inject(method="interactWithBlocks",at=@At("RETURN"))
    private void dynamics$release(List<BlockPos> blocks, CallbackInfo ci){
        if(dynamics$before!=null)Dynamics.explosion((ServerExplosion)(Object)this,dynamics$before);
        dynamics$before=null;
    }
}
