package fr.monpote.colonydrawers.mixin;

import com.minecolonies.core.entity.ai.workers.AbstractEntityAIBasic;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = AbstractEntityAIBasic.class, remap = false)
public interface AiWalkInvoker
{
    @Invoker("walkToSafePos")
    boolean colonydrawers$walkToSafePos(BlockPos pos);
}
