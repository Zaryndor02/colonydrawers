package fr.monpote.colonydrawers.mixin;

import com.minecolonies.api.colony.buildings.ICommonBuilding;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.api.util.InventoryUtils;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingWareHouse;
import fr.monpote.colonydrawers.Drawers;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

/** Compteur utilisé par les résolveurs pour décider si l'entrepôt peut fournir un objet. */
@Mixin(value = InventoryUtils.class, remap = false)
public abstract class InventoryUtilsMixin
{
    @Inject(
      method = "hasBuildingEnoughElseCount(Lcom/minecolonies/api/colony/buildings/ICommonBuilding;Lcom/minecolonies/api/crafting/ItemStorage;I)I",
      at = @At("RETURN"), cancellable = true)
    private static void colonydrawers$countStorage(final ICommonBuilding provider, final ItemStorage storage, final int count, final CallbackInfoReturnable<Integer> cir)
    {
        colonydrawers$add(provider, stack -> storage.equals(new ItemStorage(stack)), cir);
    }

    @Inject(
      method = "hasBuildingEnoughElseCount(Lcom/minecolonies/api/colony/buildings/ICommonBuilding;Ljava/util/function/Predicate;I)I",
      at = @At("RETURN"), cancellable = true)
    private static void colonydrawers$countPredicate(final ICommonBuilding provider, final Predicate<ItemStack> predicate, final int count, final CallbackInfoReturnable<Integer> cir)
    {
        colonydrawers$add(provider, predicate, cir);
    }

    private static void colonydrawers$add(final ICommonBuilding provider, final Predicate<ItemStack> predicate, final CallbackInfoReturnable<Integer> cir)
    {
        if (provider instanceof BuildingWareHouse wareHouse && wareHouse.getColony().getWorld() != null)
        {
            long total = cir.getReturnValueI();
            for (final var found : Drawers.matchingStacks(wareHouse.getColony().getWorld(), wareHouse, predicate))
            {
                total += found.getA().getCount();
            }
            cir.setReturnValue((int) Math.min(total, Integer.MAX_VALUE));
        }
    }
}
