package fr.monpote.colonydrawers.mixin;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.ai.workers.AbstractAISkeleton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = AbstractAISkeleton.class, remap = false)
public interface AiWorkerAccessor
{
    @Accessor("worker")
    AbstractEntityCitizen colonydrawers$getWorker();
}
