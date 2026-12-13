package fr.monpote.colonydrawers;

import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.util.ItemStackUtils;
import com.minecolonies.api.util.Tuple;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingWareHouse;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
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

    private static final String CONTROLLER_CLASS = "com.buuz135.functionalstorage.block.tile.StorageControllerTile";
    private static final String ACCESS_POINT_CLASS = "com.buuz135.functionalstorage.block.tile.StorageControllerExtensionTile";
    /** Durée pendant laquelle la liste des contrôleurs d'une colonie est réutilisée (ticks). */
    private static final int SCAN_INTERVAL = 100;

    /** Un bloc de stockage : access est l'endroit où le coursier doit aller, pos le bloc qui contient l'objet. */
    public record Storage(BlockPos access, BlockPos pos, IItemHandler handler, boolean cabinet, boolean remote)
    {
    }

    private record Scan(long time, List<BlockPos> positions)
    {
    }

    private static final Map<IBuilding, Scan> ACCESS_SCANS = new WeakHashMap<>();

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

    /** Storage Controller ou Controller Access Point, versions framed comprises. */
    public static boolean isAccess(final BlockEntity entity)
    {
        return isA(entity, CONTROLLER_CLASS) || isA(entity, ACCESS_POINT_CLASS);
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

    /** Positions des blocs voulus, posés dans les limites du bâtiment (chunks chargés uniquement). */
    private static List<BlockPos> findIn(final Level level, final IBuilding building, final Predicate<BlockEntity> filter)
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
                          && filter.test(entity))
                    {
                        found.add(pos.immutable());
                    }
                });
            }
        }
        return found;
    }

    private static boolean inside(final IBuilding building, final BlockPos pos)
    {
        final BlockPos a = building.getCorners().getA();
        final BlockPos b = building.getCorners().getB();
        return pos.getX() >= Math.min(a.getX(), b.getX()) && pos.getX() <= Math.max(a.getX(), b.getX())
                 && pos.getY() >= Math.min(a.getY(), b.getY()) && pos.getY() <= Math.max(a.getY(), b.getY())
                 && pos.getZ() >= Math.min(a.getZ(), b.getZ()) && pos.getZ() <= Math.max(a.getZ(), b.getZ());
    }

    /**
     * Contrôleurs et points d'accès posés dans les bâtiments de la colonie et rattachés à cet entrepôt :
     * ceux qui sont dans l'entrepôt, plus ceux des autres bâtiments dont il est l'entrepôt le plus proche.
     * Chaque contrôleur n'est ainsi compté qu'une fois, même avec plusieurs entrepôts.
     */
    private static List<BlockPos> accessBlocks(final Level level, final IBuilding wareHouse, final List<IBuilding> wareHouses)
    {
        final Scan previous = ACCESS_SCANS.get(wareHouse);
        if (previous != null && level.getGameTime() - previous.time() < SCAN_INTERVAL)
        {
            return previous.positions();
        }
        final Set<BlockPos> found = new HashSet<>();
        for (final IBuilding building : wareHouse.getColony().getServerBuildingManager().getBuildings().values())
        {
            for (final BlockPos pos : findIn(level, building, Drawers::isAccess))
            {
                IBuilding owner = wareHouses.stream().filter(other -> inside(other, pos)).findFirst().orElse(null);
                if (owner == null)
                {
                    owner = wareHouses.stream()
                              .min(java.util.Comparator.comparingDouble(other -> other.getPosition().distSqr(pos)))
                              .orElse(wareHouse);
                }
                if (owner == wareHouse)
                {
                    found.add(pos);
                }
            }
        }
        final List<BlockPos> positions = List.copyOf(found);
        ACCESS_SCANS.put(wareHouse, new Scan(level.getGameTime(), positions));
        return positions;
    }

    /** Drawers reliés au contrôleur situé à cette position, ou visé par ce point d'accès. */
    private static List<BlockPos> linkedDrawers(final Level level, final BlockPos access)
    {
        final List<BlockPos> linked = new ArrayList<>();
        BlockEntity controller = level.getBlockEntity(access);
        try
        {
            if (isA(controller, ACCESS_POINT_CLASS))
            {
                final BlockPos target = (BlockPos) controller.getClass().getMethod("getControllerPos").invoke(controller);
                controller = target != null && level.isLoaded(target) ? level.getBlockEntity(target) : null;
            }
            if (!isA(controller, CONTROLLER_CLASS))
            {
                return linked;
            }
            final Object connected = controller.getClass().getMethod("getConnectedDrawers").invoke(controller);
            for (final Object value : (List<?>) connected.getClass().getMethod("getConnectedDrawers").invoke(connected))
            {
                final BlockPos pos = BlockPos.of((Long) value);
                if (level.isLoaded(pos) && isDrawer(level.getBlockEntity(pos)))
                {
                    linked.add(pos);
                }
            }
        }
        catch (final ReflectiveOperationException e)
        {
            ColonyDrawers.LOGGER.error("Impossible de lire le contrôleur en {}", access, e);
        }
        return linked;
    }

    /** Tout le stockage d'un entrepôt : ses propres blocs, puis les drawers atteints par les contrôleurs. */
    public static List<Storage> storages(final Level level, final IBuilding wareHouse)
    {
        final List<Storage> storages = new ArrayList<>();
        final Set<BlockPos> seen = new HashSet<>();
        for (final BlockPos pos : findIn(level, wareHouse, Drawers::isStorage))
        {
            final IItemHandler handler = handlerAt(level, pos);
            if (handler != null && seen.add(pos))
            {
                storages.add(new Storage(pos, pos, handler, !isDrawer(level.getBlockEntity(pos)), false));
            }
        }

        final List<IBuilding> wareHouses = new ArrayList<>();
        for (final IBuilding building : wareHouse.getColony().getServerBuildingManager().getBuildings().values())
        {
            if (building instanceof BuildingWareHouse)
            {
                wareHouses.add(building);
            }
        }
        for (final BlockPos access : accessBlocks(level, wareHouse, wareHouses))
        {
            for (final BlockPos pos : linkedDrawers(level, access))
            {
                // Un drawer posé dans un entrepôt appartient à cet entrepôt, même relié ailleurs.
                if (wareHouses.stream().anyMatch(other -> inside(other, pos)))
                {
                    continue;
                }
                final IItemHandler handler = handlerAt(level, pos);
                if (handler != null && seen.add(pos))
                {
                    storages.add(new Storage(access, pos, handler, false, true));
                }
            }
        }
        return storages;
    }

    /** Contenu des drawers du bâtiment, découpé en piles normales comme le contenu d'un rack. */
    public static List<Tuple<ItemStack, BlockPos>> matchingStacks(final Level level, final IBuilding building, final Predicate<ItemStack> predicate)
    {
        final List<Tuple<ItemStack, BlockPos>> found = new ArrayList<>();
        for (final Storage storage : storages(level, building))
        {
            final IItemHandler handler = storage.handler();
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
                    found.add(new Tuple<>(stored.copyWithCount(size), storage.access()));
                    remaining -= size;
                }
            }
        }
        return found;
    }

    /** Prend dans un drawer l'objet demandé et le place dans l'inventaire cible. */
    public static boolean gather(final Level level, final BlockPos pos, final ItemStack wanted, final IItemHandler target)
    {
        if (wanted.isEmpty())
        {
            return false;
        }
        final List<IItemHandler> sources = new ArrayList<>();
        for (final BlockPos from : isStorage(level.getBlockEntity(pos)) ? List.of(pos) : linkedDrawers(level, pos))
        {
            final IItemHandler handler = handlerAt(level, from);
            if (handler != null)
            {
                sources.add(handler);
            }
        }

        long available = 0;
        for (final IItemHandler source : sources)
        {
            for (int slot = 0; slot < source.getSlots(); slot++)
            {
                if (matches(wanted, source.getStackInSlot(slot)))
                {
                    available += source.getStackInSlot(slot).getCount();
                }
            }
        }
        if (available < wanted.getCount())
        {
            return false;
        }

        int remaining = wanted.getCount();
        for (final IItemHandler source : sources)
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

    /** Ajoute la pile aux drawers qui contiennent déjà cet objet (un creative le détruit) et renvoie le reste. */
    public static ItemStack addToMatching(final List<Storage> storages, final ItemStack stack, final boolean simulate)
    {
        ItemStack rest = stack.copy();
        for (final Storage storage : storages)
        {
            if (storage.cabinet())
            {
                continue;
            }
            final IItemHandler drawer = storage.handler();
            for (int slot = 0; slot < drawer.getSlots() && !rest.isEmpty(); slot++)
            {
                if (ItemStack.isSameItemSameComponents(drawer.getStackInSlot(slot), rest))
                {
                    rest = drawer.insertItem(slot, rest, simulate);
                }
            }
        }
        return rest;
    }

    /** Range la pile dans un emplacement libre : Armory Cabinet ou drawer vide. Renvoie le reste. */
    public static ItemStack addToFree(final List<Storage> storages, final ItemStack stack, final boolean simulate)
    {
        ItemStack rest = stack.copy();
        if (!rest.isEmpty() && rest.getMaxStackSize() == 1)
        {
            for (final Storage storage : storages)
            {
                if (storage.cabinet())
                {
                    rest = ItemHandlerHelper.insertItem(storage.handler(), rest, simulate);
                }
            }
            // L'équipement ne va jamais occuper un drawer vide ; seaux, potions, etc. le peuvent.
            if (rest.isEmpty() || rest.isDamageableItem() || rest.isEnchantable() || rest.is(Items.ENCHANTED_BOOK))
            {
                return rest;
            }
        }
        for (final Storage storage : storages)
        {
            if (storage.cabinet())
            {
                continue;
            }
            final IItemHandler drawer = storage.handler();
            for (int slot = 0; slot < drawer.getSlots() && !rest.isEmpty(); slot++)
            {
                // Une limite Integer.MAX_VALUE signale un creative (ou le vide) : ne jamais y créer un stock infini.
                if (drawer.getStackInSlot(slot).isEmpty() && drawer.getSlotLimit(slot) != Integer.MAX_VALUE)
                {
                    rest = drawer.insertItem(slot, rest, simulate);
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
