package fr.monpote.colonydrawers.mixin;

import com.ldtteam.structurize.placement.BlockPlacementResult;
import com.ldtteam.structurize.placement.StructurePlacer;
import com.ldtteam.structurize.util.BlockInfo;
import com.ldtteam.structurize.util.ChangeStorage;
import fr.monpote.colonydrawers.Drawers;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Là où le monde contient un bloc de stockage Functional Storage, rien n'est demandé ni posé par-dessus. */
@Mixin(value = StructurePlacer.class, remap = false)
public abstract class StructurePlacerMixin
{
    @Inject(method = "handleBlockPlacement", at = @At("HEAD"), cancellable = true)
    private void colonydrawers$keepStorage(final Level world, final BlockPos worldPos, final ChangeStorage storage, final BlockInfo blockInfo,
      final CallbackInfoReturnable<BlockPlacementResult> cir)
    {
        if (Drawers.isProtected(world, worldPos))
        {
            cir.setReturnValue(new BlockPlacementResult(worldPos, BlockPlacementResult.Result.SUCCESS));
        }
    }

    @Inject(method = "getResourceRequirements", at = @At("HEAD"), cancellable = true)
    private void colonydrawers$noRequirement(final Level world, final BlockPos worldPos, final BlockPos localPos, final BlockState localState,
      final CompoundTag tileEntityData, final CallbackInfoReturnable<BlockPlacementResult> cir)
    {
        if (Drawers.isProtected(world, worldPos))
        {
            cir.setReturnValue(new BlockPlacementResult(worldPos, BlockPlacementResult.Result.SUCCESS));
        }
    }
}
