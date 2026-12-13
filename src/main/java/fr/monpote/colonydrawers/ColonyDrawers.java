package fr.monpote.colonydrawers;

import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(ColonyDrawers.MOD_ID)
public final class ColonyDrawers
{
    public static final String MOD_ID = "colonydrawers";
    static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public ColonyDrawers()
    {
        NeoForge.EVENT_BUS.addListener(Diagnostic::register);
    }
}
