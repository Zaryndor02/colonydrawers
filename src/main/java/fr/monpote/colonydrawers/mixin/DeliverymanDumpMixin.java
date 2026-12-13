package fr.monpote.colonydrawers.mixin;

import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.buildings.workerbuildings.IWareHouse;
import com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState;
import com.minecolonies.api.entity.ai.statemachine.states.IAIState;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.inventory.InventoryCitizen;
import com.minecolonies.core.entity.ai.workers.service.EntityAIWorkDeliveryman;
import fr.monpote.colonydrawers.Drawers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Avant de rentrer à l'entrepôt, le coursier passe par les contrôleurs dont les drawers attendent ses objets. */
@Mixin(value = EntityAIWorkDeliveryman.class, remap = false)
public abstract class DeliverymanDumpMixin
{
    @Shadow
    private IWareHouse getAndCheckWareHouse()
    {
        throw new AssertionError();
    }

    @Inject(method = "dump", at = @At("HEAD"), cancellable = true)
    private void colonydrawers$dumpThroughControllers(final CallbackInfoReturnable<IAIState> cir)
    {
        if (!(getAndCheckWareHouse() instanceof IBuilding wareHouse))
        {
            return;
        }
        final AbstractEntityCitizen worker = ((AiWorkerAccessor) this).colonydrawers$getWorker();
        final Level level = worker.level();
        final InventoryCitizen inventory = worker.getInventoryCitizen();
        final List<Drawers.Storage> storages = Drawers.storages(level, wareHouse);
        final List<Drawers.Storage> local = storages.stream().filter(storage -> !storage.remote()).toList();
        final List<Drawers.Storage> remote = storages.stream().filter(Drawers.Storage::remote).toList();
        if (remote.isEmpty())
        {
            return;
        }

        // Premier contrôleur où déposer au moins un objet.
        BlockPos target = null;
        for (int slot = 0; slot < inventory.getSlots() && target == null; slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty() || colonydrawers$moves(stack, Drawers.addToMatching(local, stack, true)))
            {
                continue;
            }
            final boolean fitsLocally = colonydrawers$moves(stack, Drawers.addToFree(local, stack, true));
            for (final Drawers.Storage storage : remote)
            {
                final List<Drawers.Storage> one = List.of(storage);
                if (colonydrawers$moves(stack, Drawers.addToMatching(one, stack, true))
                      || !fitsLocally && colonydrawers$moves(stack, Drawers.addToFree(one, stack, true)))
                {
                    target = storage.access();
                    break;
                }
            }
        }
        if (target == null)
        {
            return;
        }

        if (!((AiWalkInvoker) this).colonydrawers$walkToSafePos(Drawers.nearestAccess(level, target, worker.blockPosition())))
        {
            cir.setReturnValue(AIWorkerState.DUMPING);
            return;
        }

        final BlockPos here = target;
        final List<Drawers.Storage> reachable = remote.stream().filter(storage -> storage.access().equals(here)).toList();
        boolean moved = false;
        for (int slot = 0; slot < inventory.getSlots(); slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty())
            {
                continue;
            }
            ItemStack rest = Drawers.addToMatching(reachable, stack, false);
            if (!colonydrawers$moves(stack, Drawers.addToMatching(local, stack, true))
                  && !colonydrawers$moves(stack, Drawers.addToFree(local, stack, true)))
            {
                rest = Drawers.addToFree(reachable, rest, false);
            }
            final int count = stack.getCount() - rest.getCount();
            if (count > 0)
            {
                inventory.extractItem(slot, count, false);
                moved = true;
            }
        }
        // Rien n'a bougé : on laisse MineColonies terminer à l'entrepôt au lieu de tourner en rond.
        if (moved)
        {
            cir.setReturnValue(AIWorkerState.DUMPING);
        }
    }

    private static boolean colonydrawers$moves(final ItemStack before, final ItemStack rest)
    {
        return rest.getCount() < before.getCount();
    }
}
