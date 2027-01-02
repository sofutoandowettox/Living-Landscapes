package windwaves.mixin;

import net.caffeinemc.mods.sodium.client.gl.shader.uniform.GlUniformFloat4v;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import windwaves.Flow;

@Mixin(value=DefaultShaderInterface.class,remap=false)
abstract class WindUniforms {
    @Unique private GlUniformFloat4v waves$flow,waves$field;

    @Inject(method="<init>",at=@At("RETURN"))
    private void waves$bind(ShaderBindingContext ctx, ChunkShaderOptions options, CallbackInfo ci){
        waves$flow=ctx.bindUniformOptional("wwFlow",GlUniformFloat4v::new);
        waves$field=ctx.bindUniformOptional("wwField",GlUniformFloat4v::new);
    }

    @Inject(method="setupState",at=@At("TAIL"))
    private void waves$set(CallbackInfo ci){
        if(waves$flow!=null && waves$field!=null)Flow.upload(waves$flow,waves$field);
    }
}
