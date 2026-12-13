package fr.monpote.colonydrawers.mixin;

import com.ldtteam.structurize.placement.structure.IStructureHandler;
import com.ldtteam.structurize.util.BlueprintPositionInfo;
import com.minecolonies.core.entity.ai.workers.AbstractEntityAIStructure;
import fr.monpote.colonydrawers.Drawers;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Le bâtisseur ne casse pas les blocs de stockage, ni au dégagement ni à la démolition. */
@Mixin(value = AbstractEntityAIStructure.class, remap = false)
public abstract class BuilderRemovalMixin
{
    @Inject(method = {"skipClearing", "skipRemoval"}, at = @At("HEAD"), cancellable = true)
    private void colonydrawers$keepStorage(final BlueprintPositionInfo info, final BlockPos pos, final IStructureHandler handler,
      final CallbackInfoReturnable<Boolean> cir)
    {
        if (Drawers.isProtected(handler.getWorld(), pos))
        {
            cir.setReturnValue(true);
        }
    }
}
