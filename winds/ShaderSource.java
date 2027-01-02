package windwaves.mixin;

import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="net.caffeinemc.mods.sodium.client.gl.shader.ShaderLoader",remap=false)
abstract class ShaderSource {
    @Inject(method="getShaderSource",at=@At("RETURN"),cancellable=true)
    private static void waves$patch(ResourceLocation id, CallbackInfoReturnable<String> ci){
        if(!id.toString().equals("sodium:blocks/block_layer_opaque.vsh"))return;
        String anchor="vec3 position = _vert_position + translation;";
        String src=ci.getReturnValue();
        if(!src.contains(anchor))return;
        ci.setReturnValue(src.replace("void main() {","""
            uniform vec4 wwFlow;
            uniform vec4 wwField;
            void main() {
            """).replace(anchor,anchor+"""

            uint kind = _material_params >> 5u;
            float d2 = dot(position,position);
            if(kind != 0u && wwFlow.w > 0.0 && d2 < wwField.z*wwField.z){
                float base = float((_material_params >> 3u) & 3u);
                float y = mod(_vert_position.y - base + 0.5, 4.0) - 0.5;
                bool leaf = kind == 4u;
                float h = leaf ? 1.0 : clamp(kind == 5u ? y*0.5 : y,0.0,1.0);
                if(h > 0.0){
                    vec2 dir = wwFlow.xy;
                    vec2 side = vec2(-dir.y,dir.x);
                    float a = dot(position.xz,dir)*0.45 + wwFlow.z;
                    float b = dot(position.xz,side)*0.63 + wwField.x;
                    float t = wwField.y;
                    float gust = 0.54 + 0.32*sin(a + 0.72*sin(b + t)) + 0.14*sin(2.0*a + b - t);
                    float ripple = sin(4.0*a - 3.0*b + (leaf ? 2.35619449*_vert_position.y : 0.0) - 4.0*t);
                    float amp = leaf ? 0.041 : kind==3u ? 0.105 : kind==2u ? 0.155 : kind==5u ? 0.36 : 0.245;
                    float fade = 1.0 - smoothstep(wwField.w,wwField.z,sqrt(d2));
                    // Sky light estimates shelter without any extra world queries.
                    float exposure = leaf ? 1.0 : smoothstep(0.08,0.87,_vert_tex_light_coord.y);
                    float bend = amp*wwFlow.w*fade*exposure*h*(0.6+0.4*h);
                    position.xz += bend*(dir*(gust + 0.085*ripple) + side*(0.13*sin(b-t) + 0.06*ripple));
                    if(!leaf) position.y -= bend*0.09*gust*gust;
                }
            }
            _material_params &= 7u;
            """));
    }
}
