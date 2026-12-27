package dynamics.mixin;
import com.mojang.math.Transformation;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Display.class)
public interface DisplayAccess {
    @Invoker("setTransformation") void dynamics$pose(Transformation transform);
    @Invoker("setViewRange") void dynamics$range(float range);
}
