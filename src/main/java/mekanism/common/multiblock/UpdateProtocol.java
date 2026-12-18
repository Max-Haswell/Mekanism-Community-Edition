package mekanism.common.multiblock;

import mekanism.api.Coord4D;
import mekanism.common.tile.TileEntityMultiblock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public abstract class UpdateProtocol<T extends SynchronizedData<T>>
{
	public Set<TileEntity> iteratedNodes = new HashSet();
	public Set<Coord4D> innerNodes = new HashSet();
	public T structureFound = null;
	public TileEntityMultiblock<T> pointer;

	public UpdateProtocol(TileEntityMultiblock<T> tileEntity)
	{
		this.pointer = tileEntity;
	}

	public void loopThrough(TileEntity tile)
	{
		// TODO gamerforEA code start
		if (tile == null)
			return;
		// TODO gamerforEA code end

		World worldObj = tile.getWorldObj();
		int origX = tile.xCoord;
		int origY = tile.yCoord;
		int origZ = tile.zCoord;
		boolean isCorner = true;
		boolean isHollow = true;
		boolean rightBlocks = true;
		boolean rightFrame = true;
		Set<Coord4D> locations = new HashSet();
		int xmin = 0;
		int xmax = 0;
		int ymin = 0;
		int ymax = 0;
		int zmin = 0;
		int zmax = 0;
		int x = 0;
		int y = 0;
		int z = 0;
		int volume = 0;
		if (this.isViableNode(origX + 1, origY, origZ) && this.isViableNode(origX - 1, origY, origZ) || this.isViableNode(origX, origY + 1, origZ) && this.isViableNode(origX, origY - 1, origZ) || this.isViableNode(origX, origY, origZ + 1) && this.isViableNode(origX, origY, origZ - 1))
			isCorner = false;

		if (isCorner)
		{
			if (this.isViableNode(origX + 1, origY, origZ))
			{
				for (xmin = 0; this.isViableNode(origX + x + 1, origY, origZ); ++x)
				{
				}

				xmax = x;
			}
			else
			{
				for (xmax = 0; this.isViableNode(origX + x - 1, origY, origZ); --x)
				{
				}

				xmin = x;
			}

			if (this.isViableNode(origX, origY + 1, origZ))
			{
				for (ymin = 0; this.isViableNode(origX, origY + y + 1, origZ); ++y)
				{
				}

				ymax = y;
			}
			else
			{
				for (ymax = 0; this.isViableNode(origX, origY + y - 1, origZ); --y)
				{
				}

				ymin = y;
			}

			if (this.isViableNode(origX, origY, origZ + 1))
			{
				for (zmin = 0; this.isViableNode(origX, origY, origZ + z + 1); ++z)
				{
				}

				zmax = z;
			}
			else
			{
				for (zmax = 0; this.isViableNode(origX, origY, origZ + z - 1); --z)
				{
				}

				zmin = z;
			}

			for (x = xmin; x <= xmax; ++x)
			{
				for (y = ymin; y <= ymax; ++y)
				{
					for (z = zmin; z <= zmax; ++z)
					{
						if (x != xmin && x != xmax && y != ymin && y != ymax && z != zmin && z != zmax)
						{
							if (!this.isValidInnerNode(origX + x, origY + y, origZ + z))
							{
								isHollow = false;
								break;
							}

							if (!this.isAir(origX + x, origY + y, origZ + z))
								this.innerNodes.add(new Coord4D(origX + x, origY + y, origZ + z, this.pointer.getWorldObj().provider.dimensionId));

							++volume;
						}
						else
						{
							if (!this.isViableNode(origX + x, origY + y, origZ + z))
							{
								rightBlocks = false;
								break;
							}

							if (this.isFrame(Coord4D.get(tile).translate(x, y, z), origX + xmin, origX + xmax, origY + ymin, origY + ymax, origZ + zmin, origZ + zmax) && !this.isValidFrame(origX + x, origY + y, origZ + z))
							{
								rightFrame = false;
								break;
							}

							locations.add(Coord4D.get(tile).translate(x, y, z));
						}
					}

					if (!isHollow || !rightBlocks || !rightFrame)
						break;
				}

				if (!isHollow || !rightBlocks || !rightFrame)
					break;
			}
		}

		int var10000 = volume + locations.size();
		if (Math.abs(xmax - xmin) + 1 <= 18 && Math.abs(ymax - ymin) + 1 <= 18 && Math.abs(zmax - zmin) + 1 <= 18 && rightBlocks && rightFrame && isHollow && isCorner)
		{
			T structure = this.getNewStructure();
			structure.locations = locations;
			structure.volLength = Math.abs(xmax - xmin) + 1;
			structure.volHeight = Math.abs(ymax - ymin) + 1;
			structure.volWidth = Math.abs(zmax - zmin) + 1;
			structure.volume = structure.volLength * structure.volHeight * structure.volWidth;
			structure.renderLocation = Coord4D.get(tile).translate(0, 1, 0);
			structure.minLocation = Coord4D.get(tile).translate(xmin, ymin, zmin);
			structure.maxLocation = Coord4D.get(tile).translate(xmax, ymax, zmax);
			if (structure.volLength >= 3 && structure.volHeight >= 3 && structure.volWidth >= 3)
			{
				this.onStructureCreated(structure, origX, origY, origZ, xmin, xmax, ymin, ymax, zmin, zmax);
				if (structure.locations.contains(Coord4D.get(this.pointer)) && this.isCorrectCorner(Coord4D.get(tile), origX + xmin, origY + ymin, origZ + zmin) && this.canForm(structure))
				{
					this.structureFound = structure;
					return;
				}
			}
		}

		this.innerNodes.clear();
		this.iteratedNodes.add(tile);
		if (this.iteratedNodes.size() <= 2048)
			for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS)
			{
				Coord4D coord = Coord4D.get(tile).getFromSide(side);
				TileEntity tileEntity = coord.getTileEntity(tile.getWorldObj());

				// TODO gamerforEA code start
				if (tileEntity == null)
					continue;
				// TODO gamerforEA code end

				if (this.isViableNode(coord.xCoord, coord.yCoord, coord.zCoord) && !this.iteratedNodes.contains(tileEntity))
					this.loopThrough(tileEntity);
			}
	}

	protected boolean canForm(T structure)
	{
		return true;
	}

	public ForgeDirection getSide(Coord4D obj, int xmin, int xmax, int ymin, int ymax, int zmin, int zmax)
	{
		return obj.xCoord == xmin ? ForgeDirection.WEST : obj.xCoord == xmax ? ForgeDirection.EAST : obj.yCoord == ymin ? ForgeDirection.DOWN : obj.yCoord == ymax ? ForgeDirection.UP : obj.zCoord == zmin ? ForgeDirection.NORTH : obj.zCoord == zmax ? ForgeDirection.SOUTH : ForgeDirection.UNKNOWN;
	}

	protected boolean isAir(int x, int y, int z)
	{
		return this.pointer.getWorldObj().isAirBlock(x, y, z);
	}

	protected boolean isValidInnerNode(int x, int y, int z)
	{
		return this.isAir(x, y, z);
	}

	public boolean isViableNode(int x, int y, int z)
	{
		TileEntity tile = this.pointer.getWorldObj().getTileEntity(x, y, z);
		return tile instanceof IStructuralMultiblock && ((IStructuralMultiblock) tile).canInterface(this.pointer) || MultiblockManager.areEqual(tile, this.pointer);
	}

	private boolean isCorrectCorner(Coord4D obj, int xmin, int ymin, int zmin)
	{
		return obj.xCoord == xmin && obj.yCoord == ymin && obj.zCoord == zmin;
	}

	private boolean isFrame(Coord4D obj, int xmin, int xmax, int ymin, int ymax, int zmin, int zmax)
	{
		return obj.xCoord == xmin && obj.yCoord == ymin || obj.xCoord == xmax && obj.yCoord == ymin || obj.xCoord == xmin && obj.yCoord == ymax || obj.xCoord == xmax && obj.yCoord == ymax || obj.xCoord == xmin && obj.zCoord == zmin || obj.xCoord == xmax && obj.zCoord == zmin || obj.xCoord == xmin && obj.zCoord == zmax || obj.xCoord == xmax && obj.zCoord == zmax || obj.yCoord == ymin && obj.zCoord == zmin || obj.yCoord == ymax && obj.zCoord == zmin || obj.yCoord == ymin && obj.zCoord == zmax || obj.yCoord == ymax && obj.zCoord == zmax;
	}

	protected abstract boolean isValidFrame(int var1, int var2, int var3);

	protected abstract MultiblockCache<T> getNewCache();

	protected abstract T getNewStructure();

	protected abstract MultiblockManager<T> getManager();

	protected abstract void mergeCaches(List<ItemStack> var1, MultiblockCache<T> var2, MultiblockCache<T> var3);

	protected void onFormed()
	{
		for (Coord4D coord : this.structureFound.internalLocations)
		{
			TileEntity tile = coord.getTileEntity(this.pointer.getWorldObj());
			if (tile instanceof TileEntityInternalMultiblock)
				((TileEntityInternalMultiblock) tile).setMultiblock(this.structureFound.inventoryID);
		}

	}

	protected void onStructureCreated(T structure, int origX, int origY, int origZ, int xmin, int xmax, int ymin, int ymax, int zmin, int zmax)
	{
	}

	public void onStructureDestroyed(T structure)
	{
		for (Coord4D coord : structure.internalLocations)
		{
			TileEntity tile = coord.getTileEntity(this.pointer.getWorldObj());
			if (tile instanceof TileEntityInternalMultiblock)
				((TileEntityInternalMultiblock) tile).setMultiblock(null);
		}

	}

	public void killInnerNode(Coord4D coord)
	{
		TileEntity tile = coord.getTileEntity(this.pointer.getWorldObj());
		if (tile instanceof TileEntityInternalMultiblock)
			((TileEntityInternalMultiblock) tile).setMultiblock(null);

	}

	public void doUpdate()
	{
		this.loopThrough(this.pointer);
		if (this.structureFound != null)
		{
			for (TileEntity tileEntity : this.iteratedNodes)
			{
				if (!this.structureFound.locations.contains(Coord4D.get(tileEntity)))
				{
					for (TileEntity tile : this.iteratedNodes)
					{
						if (tile instanceof TileEntityMultiblock)
							((TileEntityMultiblock) tile).structure = null;
						else if (tile instanceof IStructuralMultiblock)
							((IStructuralMultiblock) tile).setController(null);
					}

					for (Coord4D coord : this.innerNodes)
					{
						this.killInnerNode(coord);
					}

					return;
				}
			}

			List<String> idsFound = new ArrayList();
			String idToUse = null;

			for (Coord4D obj : this.structureFound.locations)
			{
				TileEntity tileEntity = obj.getTileEntity(this.pointer.getWorldObj());
				if (tileEntity instanceof TileEntityMultiblock && ((TileEntityMultiblock) tileEntity).cachedID != null)
					idsFound.add(((TileEntityMultiblock) tileEntity).cachedID);
			}

			MultiblockCache<T> cache = this.getNewCache();
			List<ItemStack> rejectedItems = new ArrayList();
			if (!idsFound.isEmpty())
				for (String id : idsFound)
				{
					if (this.getManager().inventories.get(id) != null)
					{
						if (cache == null)
							cache = this.getManager().pullInventory(this.pointer.getWorldObj(), id);
						else
							this.mergeCaches(rejectedItems, cache, this.getManager().pullInventory(this.pointer.getWorldObj(), id));

						idToUse = id;
					}
				}
			else
				idToUse = this.getManager().getUniqueInventoryID();

			cache.apply(this.structureFound);
			this.structureFound.inventoryID = idToUse;
			this.onFormed();
			List<IStructuralMultiblock> structures = new ArrayList();
			Coord4D toUse = null;

			for (Coord4D obj : this.structureFound.locations)
			{
				TileEntity tileEntity = obj.getTileEntity(this.pointer.getWorldObj());
				if (tileEntity instanceof TileEntityMultiblock)
				{
					((TileEntityMultiblock) tileEntity).structure = this.structureFound;
					if (toUse == null)
						toUse = obj.clone();
				}
				else if (tileEntity instanceof IStructuralMultiblock)
					structures.add((IStructuralMultiblock) tileEntity);
			}

			for (IStructuralMultiblock node : structures)
			{
				node.setController(toUse);
				this.structureFound.locations.remove(Coord4D.get((TileEntity) node));
			}
		}
		else
		{
			for (TileEntity tile : this.iteratedNodes)
			{
				if (tile instanceof TileEntityMultiblock)
				{
					TileEntityMultiblock<T> tileEntity = (TileEntityMultiblock) tile;
					if (tileEntity.structure != null && !tileEntity.structure.destroyed)
					{
						this.onStructureDestroyed(tileEntity.structure);
						tileEntity.structure.destroyed = true;
					}

					tileEntity.structure = null;
				}
				else if (tile instanceof IStructuralMultiblock)
					((IStructuralMultiblock) tile).setController(null);
			}

			for (Coord4D coord : this.innerNodes)
			{
				this.killInnerNode(coord);
			}
		}

	}

	public abstract static class NodeChecker
	{
		public abstract boolean isValid(Coord4D var1);

		public boolean shouldContinue(int iterated)
		{
			return true;
		}
	}

	public class NodeCounter
	{
		public Set<Coord4D> iterated = new HashSet();
		public UpdateProtocol.NodeChecker checker;

		public NodeCounter(UpdateProtocol.NodeChecker c)
		{
			this.checker = c;
		}

		public void loop(Coord4D pos)
		{
			this.iterated.add(pos);
			if (this.checker.shouldContinue(this.iterated.size()))
				for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS)
				{
					Coord4D coord = pos.getFromSide(side);
					if (!this.iterated.contains(coord) && this.checker.isValid(coord))
						this.loop(coord);
				}
		}

		public int calculate(Coord4D coord)
		{
			if (!this.checker.isValid(coord))
				return 0;
			else
			{
				this.loop(coord);
				return this.iterated.size();
			}
		}
	}
}
