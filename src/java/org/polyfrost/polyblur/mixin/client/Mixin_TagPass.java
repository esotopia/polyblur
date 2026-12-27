package org.polyfrost.polyblur.mixin.client;

import net.minecraft.unmapped.C_03140863;
import org.polyfrost.polyblur.client.DeferredTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(C_03140863.class)
public class Mixin_TagPass {
    @Inject(method="m_63866511(IFJ)V", at=@At("HEAD"))
    private void polyblur$open(int pass, float delta, long end, CallbackInfo ci) {
        DeferredTags.begin();
    }
    @Inject(method="m_63866511(IFJ)V", at=@At("RETURN"))
    private void polyblur$close(int pass, float delta, long end, CallbackInfo ci) {
        DeferredTags.endPass();
    }
}
