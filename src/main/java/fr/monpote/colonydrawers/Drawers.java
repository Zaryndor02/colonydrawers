package fr.monpote.colonydrawers;

import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.util.ItemStackUtils;
import com.minecolonies.api.util.Tuple;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Accès aux drawers de Functional Storage, sans dépendance de compilation envers ce mod.
 */
public final class Drawers
{
    /** Drawers d'objets 1x1, 1x2, 2x2 (les versions "framed" héritent de cette classe). */
    private static final String DRAWER_CLASS = "com.buuz135.functionalstorage.block.tile.DrawerTile";

    private static final String CABINET_CLASS = "com.buuz135.functionalstorage.block.tile.ArmoryCabinetTile";

    /**
     * Nombre maximal de piles annoncées par emplacement. Un drawer creative annonce Integer.MAX_VALUE objets :
     * sans ce plafond, les additions de MineColonies débordent.
     */
    private static final int MAX_STACKS_PER_SLOT = 64;

    private Drawers()
    {
    }

    public static boolean isDrawer(final BlockEntity entity)
    {
        return isA(entity, DRAWER_CLASS);
    }

    /** Drawer d'objets ou Armory Cabinet. */
    public static boolean isStorage(final BlockEntity entity)
    {
        return isA(entity, DRAWER_CLASS) || isA(entity, CABINET_CLASS);
    }

    private static boolean isA(final BlockEntity entity, final String className)
    {
        if (entity == null)
        {
            return false;
        }
        for (Class<?> type = entity.getClass(); type != null; type = type.getSuperclass())
        {
            if (type.getName().equals(className))
            {
                return true;
            }
        }
        return false;
    }

    static IItemHandler handlerAt(final Level level, final BlockPos pos)
    {
        final IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        return handler != null ? handler : level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
    }

    /** Positions des drawers posés dans les limites du bâtiment (chunks chargés uniquement). */
    private static List<BlockPos> findIn(final Level level, final IBuilding building)
    {
        final net.minecraft.util.Tuple<BlockPos, BlockPos> corners = building.getCorners();
        final BlockPos a = corners.getA();
        final BlockPos b = corners.getB();
        final int minX = Math.min(a.getX(), b.getX()), maxX = Math.max(a.getX(), b.getX());
        final int minY = Math.min(a.getY(), b.getY()), maxY = Math.max(a.getY(), b.getY());
        final int minZ = Math.min(a.getZ(), b.getZ()), maxZ = Math.max(a.getZ(), b.getZ());

        final List<BlockPos> found = new ArrayList<>();
        for (int chunkX = minX >> 4; chunkX <= maxX >> 4; chunkX++)
        {
            for (int chunkZ = minZ >> 4; chunkZ <= maxZ >> 4; chunkZ++)
            {
                if (!level.hasChunk(chunkX, chunkZ))
                {
                    continue;
                }
                level.getChunk(chunkX, chunkZ).getBlockEntities().forEach((pos, entity) -> {
                    if (pos.getX() >= minX && pos.getX() <= maxX
                          && pos.getY() >= minY && pos.getY() <= maxY
                          && pos.getZ() >= minZ && pos.getZ() <= maxZ
                          && isStorage(entity))
                    {
                        found.add(pos.immutable());
                    }
                });
            }
        }
        return found;
    }

    /** Contenu des drawers du bâtiment, découpé en piles normales comme le contenu d'un rack. */
    public static List<Tuple<ItemStack, BlockPos>> matchingStacks(final Level level, final IBuilding building, final Predicate<ItemStack> predicate)
    {
        final List<Tuple<ItemStack, BlockPos>> found = new ArrayList<>();
        for (final BlockPos pos : findIn(level, building))
        {
            final IItemHandler handler = handlerAt(level, pos);
            if (handler == null)
            {
                continue;
            }
            for (int slot = 0; slot < handler.getSlots(); slot++)
            {
                final ItemStack stored = handler.getStackInSlot(slot);
                if (stored.isEmpty())
                {
                    continue;
                }
                final int max = stored.getMaxStackSize();
                int remaining = Math.min(stored.getCount(), max * MAX_STACKS_PER_SLOT);
                if (!predicate.test(stored.copyWithCount(Math.min(remaining, max))))
                {
                    continue;
                }
                while (remaining > 0)
                {
                    final int size = Math.min(remaining, max);
                    found.add(new Tuple<>(stored.copyWithCount(size), pos));
                    remaining -= size;
                }
            }
        }
        return found;
    }

    /** Prend dans un drawer l'objet demandé et le place dans l'inventaire cible. */
    public static boolean gather(final Level level, final BlockPos pos, final ItemStack wanted, final IItemHandler target)
    {
        final IItemHandler source = handlerAt(level, pos);
        if (source == null || wanted.isEmpty())
        {
            return false;
        }

        long available = 0;
        for (int slot = 0; slot < source.getSlots(); slot++)
        {
            if (matches(wanted, source.getStackInSlot(slot)))
            {
                available += source.getStackInSlot(slot).getCount();
            }
        }
        if (available < wanted.getCount())
        {
            return false;
        }

        int remaining = wanted.getCount();
        for (int slot = 0; slot < source.getSlots() && remaining > 0; slot++)
        {
            while (remaining > 0 && matches(wanted, source.getStackInSlot(slot)))
            {
                final ItemStack preview = source.extractItem(slot, Math.min(remaining, wanted.getMaxStackSize()), true);
                if (preview.isEmpty())
                {
                    break;
                }
                final int fits = preview.getCount() - ItemHandlerHelper.insertItemStacked(target, preview, true).getCount();
                if (fits <= 0)
                {
                    break;
                }
                final ItemStack taken = source.extractItem(slot, fits, false);
                if (taken.isEmpty())
                {
                    break;
                }
                final ItemStack rest = ItemHandlerHelper.insertItemStacked(target, taken, false);
                remaining -= taken.getCount() - rest.getCount();
                if (!rest.isEmpty())
                {
                    source.insertItem(slot, rest, false);
                    break;
                }
            }
        }
        return remaining < wanted.getCount();
    }

    /**
     * Range une pile dans les blocs de stockage du bâtiment et renvoie ce qui reste.
     * Ordre : drawer contenant déjà l'objet (un creative le détruit), puis drawer vide pour les objets
     * empilables, ou Armory Cabinet pour les objets non empilables.
     */
    public static ItemStack store(final Level level, final IBuilding building, final ItemStack stack)
    {
        final List<IItemHandler> drawers = new ArrayList<>();
        final List<IItemHandler> cabinets = new ArrayList<>();
        for (final BlockPos pos : findIn(level, building))
        {
            final IItemHandler handler = handlerAt(level, pos);
            if (handler != null)
            {
                (isDrawer(level.getBlockEntity(pos)) ? drawers : cabinets).add(handler);
            }
        }

        ItemStack rest = stack.copy();
        for (final IItemHandler drawer : drawers)
        {
            for (int slot = 0; slot < drawer.getSlots() && !rest.isEmpty(); slot++)
            {
                if (ItemStack.isSameItemSameComponents(drawer.getStackInSlot(slot), rest))
                {
                    rest = drawer.insertItem(slot, rest, false);
                }
            }
        }

        if (!rest.isEmpty() && rest.getMaxStackSize() == 1)
        {
            for (final IItemHandler cabinet : cabinets)
            {
                rest = ItemHandlerHelper.insertItem(cabinet, rest, false);
            }
            // L'équipement ne va jamais occuper un drawer vide ; seaux, potions, etc. le peuvent.
            if (rest.isEmpty() || rest.isDamageableItem() || rest.isEnchantable() || rest.is(Items.ENCHANTED_BOOK))
            {
                return rest;
            }
        }

        for (final IItemHandler drawer : drawers)
        {
            for (int slot = 0; slot < drawer.getSlots() && !rest.isEmpty(); slot++)
            {
                // Une limite Integer.MAX_VALUE signale un creative (ou le vide) : ne jamais y créer un stock infini.
                if (drawer.getStackInSlot(slot).isEmpty() && drawer.getSlotLimit(slot) != Integer.MAX_VALUE)
                {
                    rest = drawer.insertItem(slot, rest, false);
                }
            }
        }
        return rest;
    }

    private static boolean matches(final ItemStack wanted, final ItemStack stored)
    {
        return !stored.isEmpty() && ItemStackUtils.compareItemStacksIgnoreStackSize(wanted, stored, true, true);
    }
}
