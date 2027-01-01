package bushify.mixin;

import bushify.Atmosphere;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="org.betterx.bclib.client.render.CustomFogRenderer",remap=false)
abstract class BCLibFogMixin {
    @Inject(method="applyFogDensity(Lnet/minecraft/client/Camera;FZ)Z",at=@At("RETURN"),require=0)
    private static void bushify$mist(Camera camera,float distance,boolean thick,CallbackInfoReturnable<Boolean> result){
        if(result.getReturnValueZ())Atmosphere.bclib(camera);
    }
}
