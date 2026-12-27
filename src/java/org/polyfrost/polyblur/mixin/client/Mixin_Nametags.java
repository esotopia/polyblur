package org.polyfrost.polyblur.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.unmapped.C_42232651;
import net.minecraft.unmapped.C_53593123;
import org.polyfrost.polyblur.client.DeferredTags;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(C_53593123.class)
public class Mixin_Nametags {
    // Keep the actual renderer (including its other mixins), text, range and coordinates.
    @WrapMethod(method = "m_28017159(Lnet/minecraft/unmapped/C_42232651;Ljava/lang/String;DDDI)V")
    private void polyblur$defer(C_42232651 entity, String text, double x, double y, double z,
                                int range, Operation<Void> original) {
        if (!DeferredTags.enqueue(original, entity, text, x, y, z, range))
            original.call(entity, text, x, y, z, range);
    }
}
