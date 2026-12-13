package fr.monpote.colonydrawers.mixin;

import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.util.Tuple;
import com.minecolonies.core.tileentities.TileEntityWareHouse;
import fr.monpote.colonydrawers.Drawers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.Predicate;

/** L'entrepôt compte aussi le contenu des drawers. */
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
}
