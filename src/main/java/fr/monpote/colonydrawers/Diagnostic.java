package fr.monpote.colonydrawers;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.api.util.InventoryUtils;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingWareHouse;
import com.minecolonies.core.tileentities.TileEntityWareHouse;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.items.IItemHandler;

/** Commande /colonydrawers : montre ce que le mod voit autour du joueur. */
final class Diagnostic
{
    private static final int RADIUS = 16;

    private Diagnostic()
    {
    }

    static void register(final RegisterCommandsEvent event)
    {
        event.getDispatcher().register(Commands.literal(ColonyDrawers.MOD_ID).executes(context -> run(context.getSource())));
    }

    private static void say(final CommandSourceStack source, final String text)
    {
        ColonyDrawers.LOGGER.info("[diagnostic] {}", text);
        source.sendSystemMessage(Component.literal(text));
    }

    private static int run(final CommandSourceStack source)
    {
        final ServerLevel level = source.getLevel();
        final BlockPos here = BlockPos.containing(source.getPosition());
        say(source, "Colony Drawers " + ModList.get().getModContainerById(ColonyDrawers.MOD_ID).orElseThrow().getModInfo().getVersion());

        final IColony colony = IColonyManager.getInstance().getClosestColony(level, here);
        if (colony == null)
        {
            say(source, "Aucune colonie trouvée.");
            return 0;
        }

        int warehouses = 0;
        for (final Object building : colony.getServerBuildingManager().getBuildings().values())
        {
            if (building instanceof BuildingWareHouse wareHouse)
            {
                warehouses++;
                final var corners = wareHouse.getCorners();
                say(source, "Entrepôt " + wareHouse.getPosition().toShortString() + ", limites " + corners.getA().toShortString() + " -> " + corners.getB().toShortString());
                final var stacks = Drawers.matchingStacks(level, wareHouse, stack -> true);
                say(source, "  piles vues dans les drawers : " + stacks.size());
                final var storages = Drawers.storages(level, wareHouse);
                final long remote = storages.stream().filter(Drawers.Storage::remote).count();
                say(source, "  blocs sur place : " + (storages.size() - remote) + ", drawers via contrôleur : " + remote);
                if (!stacks.isEmpty())
                {
                    final ItemStack first = stacks.get(0).getA();
                    final int counted = InventoryUtils.hasBuildingEnoughElseCount(wareHouse, new ItemStorage(first), 1);
                    say(source, "  compteur MineColonies pour " + first.getHoverName().getString() + " : " + counted);
                    if (wareHouse.getTileEntity() instanceof TileEntityWareHouse tile)
                    {
                        final int listed = tile.getMatchingItemStacksInWarehouse(stack -> ItemStack.isSameItem(stack, first)).size();
                        say(source, "  piles proposées au coursier : " + listed);
                    }
                }
            }
        }
        say(source, "Entrepôts trouvés : " + warehouses);

        int drawers = 0;
        for (final BlockPos pos : BlockPos.betweenClosed(here.offset(-RADIUS, -4, -RADIUS), here.offset(RADIUS, 4, RADIUS)))
        {
            final BlockEntity entity = level.getBlockEntity(pos);
            if (entity == null || !entity.getClass().getName().contains("functionalstorage"))
            {
                continue;
            }
            drawers++;
            final IItemHandler handler = Drawers.handlerAt(level, pos);
            final StringBuilder line = new StringBuilder(entity.getClass().getSimpleName())
              .append(' ').append(pos.toShortString())
              .append(Drawers.isStorage(entity) ? " pris en charge" : Drawers.isAccess(entity) ? " accès au réseau" : " NON pris en charge")
              .append(handler == null ? ", contenu illisible" : ",");
            if (handler != null)
            {
                for (int slot = 0; slot < handler.getSlots(); slot++)
                {
                    final ItemStack stack = handler.getStackInSlot(slot);
                    if (!stack.isEmpty())
                    {
                        line.append(' ').append(stack.getCount()).append("x ").append(stack.getHoverName().getString());
                    }
                }
            }
            say(source, line.toString());
        }
        say(source, "Blocs Functional Storage à " + RADIUS + " blocs : " + drawers);
        return 1;
    }
}
