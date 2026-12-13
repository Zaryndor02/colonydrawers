package fr.monpote.colonydrawers.mixin;

import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.inventory.InventoryCitizen;
import com.minecolonies.api.util.Tuple;
import com.minecolonies.core.tileentities.TileEntityWareHouse;
import fr.monpote.colonydrawers.Drawers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.Predicate;

/** L'entrepôt compte le contenu des drawers et y range les objets. */
@Mixin(value = TileEntityWareHouse.class, remap = false)
public abstract class WareHouseMixin
{
    @Inject(method = "getMatchingItemStacksInWarehouse", at = @At("RETURN"))
    private void colonydrawers$addDrawers(final Predicate<ItemStack> predicate, final CallbackInfoReturnable<List<Tuple<ItemStack, BlockPos>>> cir)
    {
        final TileEntityWareHouse self = (TileEntityWareHouse) (Object) this;
        final Level level = self.getLevel();
        final IBuilding building = self.getBuilding();
        if (level != null && building != null)
        {
            cir.getReturnValue().addAll(Drawers.matchingStacks(level, building, predicate));
        }
    }

    /** Les drawers passent d'abord ; MineColonies range le reste dans les racks, ou signale l'entrepôt plein. */
    @Inject(method = "dumpInventoryIntoWareHouse", at = @At("HEAD"))
    private void colonydrawers$storeInDrawers(final InventoryCitizen inventory, final CallbackInfo ci)
    {
        final TileEntityWareHouse self = (TileEntityWareHouse) (Object) this;
        final Level level = self.getLevel();
        final IBuilding building = self.getBuilding();
        if (level == null || level.isClientSide || building == null)
        {
            return;
        }
        for (int slot = 0; slot < inventory.getSlots(); slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty())
            {
                continue;
            }
            // Sur place, seuls les blocs de l'entrepôt ; les drawers distants sont servis par le coursier lui-même.
            final var local = Drawers.storages(level, building).stream().filter(storage -> !storage.remote()).toList();
            final ItemStack rest = Drawers.addToFree(local, Drawers.addToMatching(local, stack, false), false);
            final int moved = stack.getCount() - rest.getCount();
            if (moved > 0)
            {
                inventory.extractItem(slot, moved, false);
            }
        }
    }
}
