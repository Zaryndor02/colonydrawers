package fr.monpote.colonydrawers.mixin;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.ai.workers.service.EntityAIWorkDeliveryman;
import fr.monpote.colonydrawers.Drawers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Le coursier sait prendre un objet dans un drawer. */
@Mixin(value = EntityAIWorkDeliveryman.class, remap = false)
public abstract class DeliverymanMixin
{
    @Inject(method = "gatherIfInTileEntity", at = @At("HEAD"), cancellable = true)
    private void colonydrawers$gatherFromDrawer(final BlockEntity entity, final ItemStack stack, final CallbackInfoReturnable<Boolean> cir)
    {
        if ((Drawers.isStorage(entity) || Drawers.isAccess(entity)) && entity.getLevel() != null)
        {
            final AbstractEntityCitizen worker = ((AiWorkerAccessor) this).colonydrawers$getWorker();
            cir.setReturnValue(Drawers.gather(entity.getLevel(), entity.getBlockPos(), stack, worker.getInventoryCitizen()));
        }
    }

    /** Vers un contrôleur ou un point d'accès, le coursier prend celui du réseau le plus proche de lui. */
    @ModifyArg(method = "prepareDelivery", require = 0, at = @At(value = "INVOKE",
      target = "Lcom/minecolonies/core/entity/ai/workers/service/EntityAIWorkDeliveryman;walkToSafePos(Lnet/minecraft/core/BlockPos;)Z"))
    private BlockPos colonydrawers$closestAccess(final BlockPos pos)
    {
        final AbstractEntityCitizen worker = ((AiWorkerAccessor) this).colonydrawers$getWorker();
        return Drawers.nearestAccess(worker.level(), pos, worker.blockPosition());
    }
}
