package mekanism.common.tile;

import com.gamerforea.mekanism.EventConfig;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;
import mekanism.api.Chunk3D;
import mekanism.api.Coord4D;
import mekanism.api.MekanismConfig;
import mekanism.api.Range4D;
import mekanism.common.HashList;
import mekanism.common.Mekanism;
import mekanism.common.Upgrade;
import mekanism.common.base.*;
import mekanism.common.block.BlockMachine;
import mekanism.common.content.miner.MItemStackFilter;
import mekanism.common.content.miner.MOreDictFilter;
import mekanism.common.content.miner.MinerFilter;
import mekanism.common.content.miner.ThreadMinerSearch;
import mekanism.common.content.transporter.InvStack;
import mekanism.common.content.transporter.TransporterManager;
import mekanism.common.inventory.container.ContainerFilter;
import mekanism.common.inventory.container.ContainerNull;
import mekanism.common.network.PacketTileEntity;
import mekanism.common.tile.component.TileComponentSecurity;
import mekanism.common.tile.component.TileComponentUpgrade;
import mekanism.common.util.*;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.common.util.ForgeDirection;

import java.io.Serializable;
import java.util.*;

public class TileEntityDigitalMiner extends TileEntityElectricBlock
		implements IUpgradeTile, IRedstoneControl, IActiveState, ISustainedData, IAdvancedBoundingBlock
{
	public static int[] EJECT_INV;
	public Map<Chunk3D, BitSet> oresToMine = new HashMap<>();
	public Map<Integer, MinerFilter> replaceMap = new HashMap<>();
	public HashList<MinerFilter> filters = new HashList<>();
	public ThreadMinerSearch searcher = new ThreadMinerSearch(this);
	public final double BASE_ENERGY_USAGE = MekanismConfig.usage.digitalMinerUsage;
	public double energyUsage = MekanismConfig.usage.digitalMinerUsage;
	public int radius;
	public boolean inverse;
	public int minY = 0;
	public int maxY = 60;
	public boolean doEject = false;
	public boolean doPull = false;
	public ItemStack missingStack = null;
	public int BASE_DELAY = 80;
	public int delay;
	public int delayLength;
	public int clientToMine;
	public boolean isActive;
	public boolean clientActive;
	public boolean silkTouch;
	public boolean running;
	public double prevEnergy;
	public int delayTicks;
	public boolean initCalc;
	public int numPowering;
	public boolean clientRendering;
	public IRedstoneControl.RedstoneControl controlType;
	public TileComponentUpgrade upgradeComponent;
	public TileComponentSecurity securityComponent;
	public String[] methods;

	public TileEntityDigitalMiner()
	{
		super("DigitalMiner", BlockMachine.MachineType.DIGITAL_MINER.baseEnergy);
		this.delayLength = this.BASE_DELAY;
		this.initCalc = false;
		this.clientRendering = false;
		this.controlType = IRedstoneControl.RedstoneControl.DISABLED;
		this.upgradeComponent = new TileComponentUpgrade(this, 28);
		this.securityComponent = new TileComponentSecurity(this);
		this.methods = new String[] { "setRadius", "setMin", "setMax", "addFilter", "removeFilter", "addOreFilter", "removeOreFilter", "reset", "start", "stop", "getToMine" };
		this.inventory = new ItemStack[29];
		this.radius = 10;
	}

	// TODO gamerforEA code start
	protected boolean cantBreak(Coord4D coord)
	{
		Block block = coord.getBlock(this.worldObj);
		int meta = coord.getMetadata(this.worldObj);

		if (block.getBlockHardness(this.worldObj, coord.xCoord, coord.yCoord, coord.zCoord) < 0)
			return true;

		if (EventConfig.digitalMinerBlackList.contains(block, meta))
			return true;

		return this.fake.cantBreak(coord.xCoord, coord.yCoord, coord.zCoord);
	}
	// TODO gamerforEA code end

	@Override
	public void onUpdate()
	{
		super.onUpdate();
		if (this.getActive())
			for (EntityPlayer player : (HashSet<EntityPlayer>) this.playersUsing.clone())
			{
				if (player.openContainer instanceof ContainerNull || player.openContainer instanceof ContainerFilter)
					player.closeScreen();
			}

		if (!this.worldObj.isRemote)
		{
			if (!this.initCalc)
			{
				if (this.searcher.state == ThreadMinerSearch.State.FINISHED)
				{
					boolean prevRunning = this.running;
					this.reset();
					this.start();
					this.running = prevRunning;
				}

				this.initCalc = true;
			}

			ChargeUtils.discharge(27, this);
			if (MekanismUtils.canFunction(this) && this.running && this.getEnergy() >= this.getPerTick() && this.searcher.state == ThreadMinerSearch.State.FINISHED && this.oresToMine.size() > 0)
			{
				this.setActive(true);
				if (this.delay > 0)
					--this.delay;

				this.setEnergy(this.getEnergy() - this.getPerTick());
				if (this.delay == 0)
				{
					Set<Chunk3D> toRemove = new HashSet<>();
					boolean did = false;

					for (Chunk3D chunk : this.oresToMine.keySet())
					{
						BitSet set = this.oresToMine.get(chunk);
						int next = 0;

						while (true)
						{
							int index = set.nextSetBit(next);
							Coord4D coord = this.getCoordFromIndex(index);
							if (index == -1)
							{
								toRemove.add(chunk);
								break;
							}

							if (!coord.exists(this.worldObj))
							{
								set.clear(index);
								if (set.cardinality() == 0)
									toRemove.add(chunk);

								next = index + 1;
							}
							else
							{
								Block block = coord.getBlock(this.worldObj);
								int meta = coord.getMetadata(this.worldObj);

								// TODO gamerforEA add condition [3]
								if (block != null && !coord.isAirBlock(this.worldObj) && !this.cantBreak(coord))
								{
									boolean hasFilter = false;

									for (MinerFilter filter : this.filters)
									{
										if (filter.canFilter(new ItemStack(block, 1, meta)))
										{
											hasFilter = true;
											break;
										}
									}

									label502:
									{
										if (this.inverse)
										{
											if (!hasFilter)
												break label502;
										}
										else if (hasFilter)
											break label502;

										set.clear(index);
										if (set.cardinality() == 0)
										{
											toRemove.add(chunk);
											break;
										}

										next = index + 1;
										continue;
									}

									List<ItemStack> drops = MinerUtils.getDrops(this.worldObj, coord, this.silkTouch);
									if (this.canInsert(drops) && this.setReplace(coord, index))
									{
										did = true;
										this.add(drops);
										set.clear(index);
										if (set.cardinality() == 0)
											toRemove.add(chunk);

										this.worldObj.playAuxSFXAtEntity(null, 2001, coord.xCoord, coord.yCoord, coord.zCoord, Block.getIdFromBlock(block) + (meta << 12));
										this.missingStack = null;
									}

									break;
								}

								set.clear(index);
								if (set.cardinality() == 0)
									toRemove.add(chunk);

								next = index + 1;
							}
						}

						if (did)
							break;
					}

					for (Chunk3D chunk : toRemove)
					{
						this.oresToMine.remove(chunk);
					}

					this.delay = this.getDelay();
				}
			}
			else if (this.prevEnergy >= this.getEnergy())
				this.setActive(false);

			if (this.doEject && this.delayTicks == 0 && this.getTopEject(false, null) != null && this.getEjectInv() != null && this.getEjectTile() != null)
			{
				if (this.getEjectInv() instanceof IInventory)
				{
					ItemStack remains = InventoryUtils.putStackInInventory((IInventory) this.getEjectInv(), this.getTopEject(false, null), ForgeDirection.getOrientation(this.facing).getOpposite().ordinal(), false);
					this.getTopEject(true, remains);
				}
				else if (this.getEjectInv() instanceof ITransporterTile)
				{
					ItemStack rejected = TransporterUtils.insert(this.getEjectTile(), ((ITransporterTile) this.getEjectInv()).getTransmitter(), this.getTopEject(false, null), null, true, 0);
					if (TransporterManager.didEmit(this.getTopEject(false, null), rejected))
						this.getTopEject(true, rejected);
				}

				this.delayTicks = 10;
			}
			else if (this.delayTicks > 0)
				--this.delayTicks;

			if (this.playersUsing.size() > 0)
				for (EntityPlayer player : this.playersUsing)
				{
					Mekanism.packetHandler.sendTo(new PacketTileEntity.TileEntityMessage(Coord4D.get(this), this.getSmallPacket(new ArrayList<>())), (EntityPlayerMP) player);
				}

			this.prevEnergy = this.getEnergy();
		}

	}

	public double getPerTick()
	{
		double ret = this.energyUsage;
		if (this.silkTouch)
			ret *= 6.0D;

		int baseRad = Math.max(this.radius - 10, 0);
		ret = ret * (1.0F + baseRad / 22.0F);
		int baseHeight = Math.max(this.maxY - this.minY - 60, 0);
		ret = ret * (1.0F + baseHeight / 195.0F);
		return ret;
	}

	public int getDelay()
	{
		return this.delayLength;
	}

	public boolean setReplace(Coord4D obj, int index)
	{
		/* TODO gamerforEA code replace, old code:
		Block block = obj.getBlock(super.worldObj);
		int meta = obj.getMetadata(super.worldObj);
		EntityPlayer dummy = Mekanism.proxy.getDummyPlayer((WorldServer) super.worldObj, (double) super.xCoord, (double) super.yCoord, (double) super.zCoord).get();
		BreakEvent event = new BreakEvent(obj.xCoord, obj.yCoord, obj.zCoord, super.worldObj, block, meta, dummy);
		MinecraftForge.EVENT_BUS.post(event);
		if (!event.isCanceled()) */
		if (!this.cantBreak(obj))
		// TODO gamerforEA code end
		{
			ItemStack stack = this.getReplace(index);
			if (stack != null)
			{
				this.worldObj.setBlock(obj.xCoord, obj.yCoord, obj.zCoord, Block.getBlockFromItem(stack.getItem()), stack.getItemDamage(), 3);
				if (obj.getBlock(this.worldObj) != null && !obj.getBlock(this.worldObj).canBlockStay(this.worldObj, obj.xCoord, obj.yCoord, obj.zCoord))
				{
					obj.getBlock(this.worldObj).dropBlockAsItem(this.worldObj, obj.xCoord, obj.yCoord, obj.zCoord, obj.getMetadata(this.worldObj), 1);
					this.worldObj.setBlockToAir(obj.xCoord, obj.yCoord, obj.zCoord);
				}

				return true;
			}
			MinerFilter filter = this.replaceMap.get(index);
			if (filter != null && filter.replaceStack != null && filter.requireStack)
			{
				this.missingStack = filter.replaceStack;
				return false;
			}
			this.worldObj.setBlockToAir(obj.xCoord, obj.yCoord, obj.zCoord);
			return true;
		}
		return false;
	}

	public ItemStack getReplace(int index)
	{
		MinerFilter filter = this.replaceMap.get(index);
		if (filter != null && filter.replaceStack != null)
		{
			for (int i = 0; i < 27; ++i)
			{
				if (this.inventory[i] != null && this.inventory[i].isItemEqual(filter.replaceStack))
				{
					--this.inventory[i].stackSize;
					if (this.inventory[i].stackSize == 0)
						this.inventory[i] = null;

					return MekanismUtils.size(filter.replaceStack, 1);
				}
			}

			if (this.doPull && this.getPullInv() instanceof IInventory)
			{
				InvStack stack = InventoryUtils.takeDefinedItem((IInventory) this.getPullInv(), 1, filter.replaceStack.copy(), 1, 1);
				if (stack != null)
				{
					stack.use();
					return MekanismUtils.size(filter.replaceStack, 1);
				}
			}

			return null;
		}
		return null;
	}

	public ItemStack[] copy(ItemStack[] stacks)
	{
		ItemStack[] toReturn = new ItemStack[stacks.length];

		for (int i = 0; i < stacks.length; ++i)
		{
			toReturn[i] = stacks[i] != null ? stacks[i].copy() : null;
		}

		return toReturn;
	}

	public ItemStack getTopEject(boolean remove, ItemStack reject)
	{
		for (int i = 26; i >= 0; --i)
		{
			ItemStack stack = this.inventory[i];
			if (stack != null && !this.isReplaceStack(stack))
			{
				if (remove)
					this.inventory[i] = reject;

				return stack;
			}
		}

		return null;
	}

	public boolean canInsert(List<ItemStack> stacks)
	{
		if (stacks.isEmpty())
			return true;
		ItemStack[] testInv = this.copy(this.inventory);
		int added = 0;

		for (ItemStack stack : stacks)
		{
			if (stack != null && stack.getItem() != null)
				for (int i = 0; i < 27; ++i)
				{
					if (testInv[i] != null && testInv[i].getItem() == null)
						testInv[i] = null;

					if (testInv[i] == null)
					{
						testInv[i] = stack;
						++added;
						break;
					}

					if (testInv[i].isItemEqual(stack) && testInv[i].stackSize + stack.stackSize <= stack.getMaxStackSize())
					{
						// TODO gamerforEA code start
						if (!ItemStack.areItemStackTagsEqual(testInv[i], stack))
							continue;
						// TODO gamerforEA code end

						testInv[i].stackSize += stack.stackSize;
						++added;
						break;
					}
				}
		}

		return added == stacks.size();
	}

	public TileEntity getPullInv()
	{
		return Coord4D.get(this).translate(0, 2, 0).getTileEntity(this.worldObj);
	}

	public TileEntity getEjectInv()
	{
		ForgeDirection side = ForgeDirection.getOrientation(this.facing).getOpposite();
		return new Coord4D(this.xCoord + side.offsetX * 2, this.yCoord + 1, this.zCoord + side.offsetZ * 2, this.worldObj.provider.dimensionId).getTileEntity(this.worldObj);
	}

	public void add(List<ItemStack> stacks)
	{
		if (!stacks.isEmpty())
			for (ItemStack stack : stacks)
			{
				for (int i = 0; i < 27; ++i)
				{
					if (this.inventory[i] == null)
					{
						this.inventory[i] = stack;
						break;
					}

					if (this.inventory[i].isItemEqual(stack) && this.inventory[i].stackSize + stack.stackSize <= stack.getMaxStackSize())
					{
						// TODO gamerforEA code start
						if (!ItemStack.areItemStackTagsEqual(this.inventory[i], stack))
							continue;
						// TODO gamerforEA code end

						this.inventory[i].stackSize += stack.stackSize;
						break;
					}
				}
			}
	}

	public void start()
	{
		if (this.searcher.state == ThreadMinerSearch.State.IDLE)
			this.searcher.start();

		this.running = true;
		MekanismUtils.saveChunk(this);
	}

	public void stop()
	{
		if (this.searcher.state == ThreadMinerSearch.State.SEARCHING)
		{
			this.searcher.interrupt();
			this.reset();
		}
		else
		{
			if (this.searcher.state == ThreadMinerSearch.State.FINISHED)
				this.running = false;

			MekanismUtils.saveChunk(this);
		}
	}

	public void reset()
	{
		this.searcher = new ThreadMinerSearch(this);
		this.running = false;
		this.oresToMine.clear();
		this.replaceMap.clear();
		this.missingStack = null;
		this.setActive(false);
		MekanismUtils.saveChunk(this);
	}

	public boolean isReplaceStack(ItemStack stack)
	{
		for (MinerFilter filter : this.filters)
		{
			if (filter.replaceStack != null && filter.replaceStack.isItemEqual(stack))
				return true;
		}

		return false;
	}

	public int getSize()
	{
		int size = 0;

		for (Chunk3D chunk : this.oresToMine.keySet())
		{
			size += this.oresToMine.get(chunk).cardinality();
		}

		return size;
	}

	@Override
	public void openInventory()
	{
		super.openInventory();
		if (!this.worldObj.isRemote)
			for (EntityPlayer player : this.playersUsing)
			{
				Mekanism.packetHandler.sendTo(new PacketTileEntity.TileEntityMessage(Coord4D.get(this), this.getNetworkedData(new ArrayList())), (EntityPlayerMP) player);
			}

	}

	@Override
	public void readFromNBT(NBTTagCompound nbtTags)
	{
		super.readFromNBT(nbtTags);
		this.radius = nbtTags.getInteger("radius");
		this.minY = nbtTags.getInteger("minY");
		this.maxY = nbtTags.getInteger("maxY");
		this.doEject = nbtTags.getBoolean("doEject");
		this.doPull = nbtTags.getBoolean("doPull");
		this.isActive = nbtTags.getBoolean("isActive");
		this.running = nbtTags.getBoolean("running");
		this.delay = nbtTags.getInteger("delay");
		this.silkTouch = nbtTags.getBoolean("silkTouch");
		this.numPowering = nbtTags.getInteger("numPowering");
		this.searcher.state = ThreadMinerSearch.State.values()[nbtTags.getInteger("state")];
		this.controlType = IRedstoneControl.RedstoneControl.values()[nbtTags.getInteger("controlType")];
		this.inverse = nbtTags.getBoolean("inverse");
		if (nbtTags.hasKey("filters"))
		{
			NBTTagList tagList = nbtTags.getTagList("filters", 10);

			for (int i = 0; i < tagList.tagCount(); ++i)
			{
				this.filters.add(MinerFilter.readFromNBT(tagList.getCompoundTagAt(i)));
			}
		}

	}

	@Override
	public void writeToNBT(NBTTagCompound nbtTags)
	{
		super.writeToNBT(nbtTags);
		if (this.searcher.state == ThreadMinerSearch.State.SEARCHING)
			this.reset();

		nbtTags.setInteger("radius", this.radius);
		nbtTags.setInteger("minY", this.minY);
		nbtTags.setInteger("maxY", this.maxY);
		nbtTags.setBoolean("doEject", this.doEject);
		nbtTags.setBoolean("doPull", this.doPull);
		nbtTags.setBoolean("isActive", this.isActive);
		nbtTags.setBoolean("running", this.running);
		nbtTags.setInteger("delay", this.delay);
		nbtTags.setBoolean("silkTouch", this.silkTouch);
		nbtTags.setInteger("numPowering", this.numPowering);
		nbtTags.setInteger("state", this.searcher.state.ordinal());
		nbtTags.setInteger("controlType", this.controlType.ordinal());
		nbtTags.setBoolean("inverse", this.inverse);
		NBTTagList filterTags = new NBTTagList();

		for (MinerFilter filter : this.filters)
		{
			filterTags.appendTag(filter.write(new NBTTagCompound()));
		}

		if (filterTags.tagCount() != 0)
			nbtTags.setTag("filters", filterTags);

	}

	@Override
	public void handlePacketData(ByteBuf dataStream)
	{
		if (!this.worldObj.isRemote)
		{
			int type = dataStream.readInt();
			if (type == 0)
				this.doEject = !this.doEject;
			else if (type == 1)
				this.doPull = !this.doPull;
			else if (type != 2)
				if (type == 3)
					this.start();
				else if (type == 4)
					this.stop();
				else if (type == 5)
					this.reset();
				else if (type == 6)
					this.radius = dataStream.readInt();
				else if (type == 7)
					this.minY = dataStream.readInt();
				else if (type == 8)
					this.maxY = dataStream.readInt();
				else if (type == 9)
					this.silkTouch = !this.silkTouch;
				else if (type == 10)
					this.inverse = !this.inverse;
				else if (type == 11)
				{
					int filterIndex = dataStream.readInt();
					this.filters.swap(filterIndex, filterIndex - 1);
					this.openInventory();
				}
				else if (type == 12)
				{
					int filterIndex = dataStream.readInt();
					this.filters.swap(filterIndex, filterIndex + 1);
					this.openInventory();
				}

			MekanismUtils.saveChunk(this);

			for (EntityPlayer player : this.playersUsing)
			{
				Mekanism.packetHandler.sendTo(new PacketTileEntity.TileEntityMessage(Coord4D.get(this), this.getGenericPacket(new ArrayList<Serializable>())), (EntityPlayerMP) player);
			}

		}
		else
		{
			super.handlePacketData(dataStream);
			if (this.worldObj.isRemote)
			{
				int type = dataStream.readInt();
				if (type == 0)
				{
					this.radius = dataStream.readInt();
					this.minY = dataStream.readInt();
					this.maxY = dataStream.readInt();
					this.doEject = dataStream.readBoolean();
					this.doPull = dataStream.readBoolean();
					this.clientActive = dataStream.readBoolean();
					this.running = dataStream.readBoolean();
					this.silkTouch = dataStream.readBoolean();
					this.numPowering = dataStream.readInt();
					this.searcher.state = ThreadMinerSearch.State.values()[dataStream.readInt()];
					this.clientToMine = dataStream.readInt();
					this.controlType = IRedstoneControl.RedstoneControl.values()[dataStream.readInt()];
					this.inverse = dataStream.readBoolean();
					if (dataStream.readBoolean())
						this.missingStack = new ItemStack(Item.getItemById(dataStream.readInt()), 1, dataStream.readInt());
					else
						this.missingStack = null;

					this.filters.clear();
					int amount = dataStream.readInt();

					for (int i = 0; i < amount; ++i)
					{
						this.filters.add(MinerFilter.readFromPacket(dataStream));
					}
				}
				else if (type == 1)
				{
					this.radius = dataStream.readInt();
					this.minY = dataStream.readInt();
					this.maxY = dataStream.readInt();
					this.doEject = dataStream.readBoolean();
					this.doPull = dataStream.readBoolean();
					this.clientActive = dataStream.readBoolean();
					this.running = dataStream.readBoolean();
					this.silkTouch = dataStream.readBoolean();
					this.numPowering = dataStream.readInt();
					this.searcher.state = ThreadMinerSearch.State.values()[dataStream.readInt()];
					this.clientToMine = dataStream.readInt();
					this.controlType = IRedstoneControl.RedstoneControl.values()[dataStream.readInt()];
					this.inverse = dataStream.readBoolean();
					if (dataStream.readBoolean())
						this.missingStack = new ItemStack(Item.getItemById(dataStream.readInt()), 1, dataStream.readInt());
					else
						this.missingStack = null;
				}
				else if (type == 2)
				{
					this.filters.clear();
					int amount = dataStream.readInt();

					for (int i = 0; i < amount; ++i)
					{
						this.filters.add(MinerFilter.readFromPacket(dataStream));
					}
				}
				else if (type == 3)
				{
					this.clientActive = dataStream.readBoolean();
					this.running = dataStream.readBoolean();
					this.clientToMine = dataStream.readInt();
					if (dataStream.readBoolean())
						this.missingStack = new ItemStack(Item.getItemById(dataStream.readInt()), 1, dataStream.readInt());
					else
						this.missingStack = null;
				}

				if (this.clientActive != this.isActive)
				{
					this.isActive = this.clientActive;
					MekanismUtils.updateBlock(this.worldObj, this.xCoord, this.yCoord, this.zCoord);
				}
			}

		}
	}

	@Override
	public ArrayList getNetworkedData(ArrayList data)
	{
		super.getNetworkedData(data);
		data.add(0);
		data.add(this.radius);
		data.add(this.minY);
		data.add(this.maxY);
		data.add(this.doEject);
		data.add(this.doPull);
		data.add(this.isActive);
		data.add(this.running);
		data.add(this.silkTouch);
		data.add(this.numPowering);
		data.add(this.searcher.state.ordinal());
		if (this.searcher.state == ThreadMinerSearch.State.SEARCHING)
			data.add(this.searcher.found);
		else
			data.add(this.getSize());

		data.add(this.controlType.ordinal());
		data.add(this.inverse);
		if (this.missingStack != null)
		{
			data.add(Boolean.TRUE);
			data.add(MekanismUtils.getID(this.missingStack));
			data.add(this.missingStack.getItemDamage());
		}
		else
			data.add(Boolean.FALSE);

		data.add(this.filters.size());

		for (MinerFilter filter : this.filters)
		{
			filter.write(data);
		}

		return data;
	}

	public ArrayList<Serializable> getSmallPacket(ArrayList<Serializable> data)
	{
		super.getNetworkedData(data);
		data.add(3);
		data.add(this.isActive);
		data.add(this.running);
		if (this.searcher.state == ThreadMinerSearch.State.SEARCHING)
			data.add(this.searcher.found);
		else
			data.add(this.getSize());

		if (this.missingStack != null)
		{
			data.add(Boolean.TRUE);
			data.add(MekanismUtils.getID(this.missingStack));
			data.add(this.missingStack.getItemDamage());
		}
		else
			data.add(Boolean.FALSE);

		return data;
	}

	public ArrayList<Serializable> getGenericPacket(ArrayList<Serializable> data)
	{
		super.getNetworkedData(data);
		data.add(1);
		data.add(this.radius);
		data.add(this.minY);
		data.add(this.maxY);
		data.add(this.doEject);
		data.add(this.doPull);
		data.add(this.isActive);
		data.add(this.running);
		data.add(this.silkTouch);
		data.add(this.numPowering);
		data.add(this.searcher.state.ordinal());
		if (this.searcher.state == ThreadMinerSearch.State.SEARCHING)
			data.add(this.searcher.found);
		else
			data.add(this.getSize());

		data.add(this.controlType.ordinal());
		data.add(this.inverse);
		if (this.missingStack != null)
		{
			data.add(Boolean.TRUE);
			data.add(MekanismUtils.getID(this.missingStack));
			data.add(this.missingStack.getItemDamage());
		}
		else
			data.add(Boolean.FALSE);

		return data;
	}

	public ArrayList<Integer> getFilterPacket(ArrayList<Integer> data)
	{
		super.getNetworkedData(data);
		data.add(2);
		data.add(this.filters.size());

		for (MinerFilter filter : this.filters)
		{
			filter.write(data);
		}

		return data;
	}

	public int getTotalSize()
	{
		return this.getDiameter() * this.getDiameter() * (this.maxY - this.minY + 1);
	}

	public int getDiameter()
	{
		return this.radius * 2 + 1;
	}

	public Coord4D getStartingCoord()
	{
		return new Coord4D(this.xCoord - this.radius, this.minY, this.zCoord - this.radius, this.worldObj.provider.dimensionId);
	}

	public Coord4D getCoordFromIndex(int index)
	{
		int diameter = this.getDiameter();
		Coord4D start = this.getStartingCoord();
		int x = start.xCoord + index % diameter;
		int z = start.zCoord + index / diameter % diameter;
		int y = start.yCoord + index / diameter / diameter;
		return new Coord4D(x, y, z, this.worldObj.provider.dimensionId);
	}

	@Override
	public boolean isPowered()
	{
		return this.redstone || this.numPowering > 0;
	}

	@Override
	public boolean canPulse()
	{
		return false;
	}

	@Override
	public IRedstoneControl.RedstoneControl getControlType()
	{
		return this.controlType;
	}

	@Override
	public void setControlType(IRedstoneControl.RedstoneControl type)
	{
		this.controlType = type;
		MekanismUtils.saveChunk(this);
	}

	@Override
	public TileComponentUpgrade getComponent()
	{
		return this.upgradeComponent;
	}

	@Override
	public void setActive(boolean active)
	{
		this.isActive = active;
		if (this.clientActive != active)
		{
			Mekanism.packetHandler.sendToReceivers(new PacketTileEntity.TileEntityMessage(Coord4D.get(this), this.getNetworkedData(new ArrayList())), new Range4D(Coord4D.get(this)));
			this.clientActive = active;
		}

	}

	@Override
	public boolean getActive()
	{
		return this.isActive;
	}

	@Override
	public boolean renderUpdate()
	{
		return false;
	}

	@Override
	public boolean lightUpdate()
	{
		return false;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public AxisAlignedBB getRenderBoundingBox()
	{
		return TileEntity.INFINITE_EXTENT_AABB;
	}

	@Override
	public void onPlace()
	{
		for (int x = this.xCoord - 1; x <= this.xCoord + 1; ++x)
		{
			for (int y = this.yCoord; y <= this.yCoord + 1; ++y)
			{
				for (int z = this.zCoord - 1; z <= this.zCoord + 1; ++z)
				{
					if (x != this.xCoord || y != this.yCoord || z != this.zCoord)
					{
						MekanismUtils.makeAdvancedBoundingBlock(this.worldObj, new Coord4D(x, y, z, this.worldObj.provider.dimensionId), Coord4D.get(this));
						this.worldObj.func_147453_f(x, y, z, this.getBlockType());
					}
				}
			}
		}

	}

	@Override
	public boolean canSetFacing(int side)
	{
		return side != 0 && side != 1;
	}

	@Override
	public void onBreak()
	{
		for (int x = this.xCoord - 1; x <= this.xCoord + 1; ++x)
		{
			for (int y = this.yCoord; y <= this.yCoord + 1; ++y)
			{
				for (int z = this.zCoord - 1; z <= this.zCoord + 1; ++z)
				{
					this.worldObj.setBlockToAir(x, y, z);
				}
			}
		}

	}

	@Override
	public int[] getAccessibleSlotsFromSide(int side)
	{
		return InventoryUtils.EMPTY;
	}

	public TileEntity getEjectTile()
	{
		ForgeDirection side = ForgeDirection.getOrientation(this.facing).getOpposite();
		return new Coord4D(this.xCoord + side.offsetX, this.yCoord + 1, this.zCoord + side.offsetZ, this.worldObj.provider.dimensionId).getTileEntity(this.worldObj);
	}

	@Override
	public int[] getBoundSlots(Coord4D location, int side)
	{
		ForgeDirection dir = ForgeDirection.getOrientation(this.facing).getOpposite();
		Coord4D eject = Coord4D.get(this).translate(dir.offsetX, 1, dir.offsetZ);
		Coord4D pull = Coord4D.get(this).translate(0, 1, 0);
		if (location.equals(eject) && side == dir.ordinal() || location.equals(pull) && side == 1)
		{
			if (EJECT_INV == null)
			{
				EJECT_INV = new int[27];

				for (int i = 0; i < EJECT_INV.length; EJECT_INV[i] = i++)
				{
				}
			}

			return EJECT_INV;
		}
		return InventoryUtils.EMPTY;
	}

	@Override
	public boolean canBoundInsert(Coord4D location, int i, ItemStack itemstack)
	{
		ForgeDirection side = ForgeDirection.getOrientation(this.facing).getOpposite();
		Coord4D eject = Coord4D.get(this).translate(side.offsetX, 1, side.offsetZ);
		Coord4D pull = Coord4D.get(this).translate(0, 1, 0);
		return !location.equals(eject) && location.equals(pull) && itemstack != null && this.isReplaceStack(itemstack);
	}

	@Override
	public boolean canBoundExtract(Coord4D location, int i, ItemStack itemstack, int j)
	{
		ForgeDirection side = ForgeDirection.getOrientation(this.facing).getOpposite();
		Coord4D eject = new Coord4D(this.xCoord + side.offsetX, this.yCoord + 1, this.zCoord + side.offsetZ, this.worldObj.provider.dimensionId);
		Coord4D pull = new Coord4D(this.xCoord, this.yCoord + 1, this.zCoord, this.worldObj.provider.dimensionId);
		return location.equals(eject) ? itemstack == null || !this.isReplaceStack(itemstack) : location.equals(pull) ? false : false;
	}

	@Override
	public void onPower()
	{
		++this.numPowering;
	}

	@Override
	public void onNoPower()
	{
		--this.numPowering;
	}

	@Override
	public String[] getMethods()
	{
		return this.methods;
	}

	@Override
	public Object[] invoke(int method, Object[] arguments)
	{
		if (arguments.length > 0)
		{
			int num = 0;

			if (arguments[0] instanceof Double)
				num = ((Double) arguments[0]).intValue();
			else if (arguments[0] instanceof String && method != 5 && method != 6)
				num = Integer.parseInt((String) arguments[0]);

			if (num != 0)
			{
				if (method == 0)
					this.radius = num;
				else if (method == 1)
					this.minY = num;
				else if (method == 2)
					this.maxY = num;
				else if (method == 3)
				{
					int meta = 0;

					if (arguments.length > 1)
						if (arguments[1] instanceof Double)
							meta = ((Double) arguments[1]).intValue();
						else if (arguments[1] instanceof String)
							meta = Integer.parseInt((String) arguments[1]);

					this.filters.add(new MItemStackFilter(new ItemStack(Item.getItemById(num), 1, meta)));
				}
				else if (method == 4)
				{
					Iterator<MinerFilter> iter = this.filters.iterator();

					while (iter.hasNext())
					{
						MinerFilter filter = iter.next();

						if (filter instanceof MItemStackFilter)
							if (MekanismUtils.getID(((MItemStackFilter) filter).itemType) == num)
								iter.remove();
					}
				}
				else if (method == 5)
				{
					String ore = (String) arguments[0];
					MOreDictFilter filter = new MOreDictFilter();

					filter.oreDictName = ore;
					this.filters.add(filter);
				}
				else if (method == 6)
				{
					String ore = (String) arguments[0];
					Iterator<MinerFilter> iter = this.filters.iterator();

					while (iter.hasNext())
					{
						MinerFilter filter = iter.next();

						if (filter instanceof MOreDictFilter)
							if (((MOreDictFilter) filter).oreDictName == ore)
								iter.remove();
					}
				}
			}
			else if (method == 7)
				this.reset();
			else if (method == 8)
				this.start();
			else if (method == 9)
				this.stop();
			else if (method == 10)
				return new Object[] { this.searcher != null ? this.searcher.found : 0 };
		}

		for (EntityPlayer player : this.playersUsing)
		{
			Mekanism.packetHandler.sendTo(new PacketTileEntity.TileEntityMessage(Coord4D.get(this), this.getGenericPacket(new ArrayList<>())), (EntityPlayerMP) player);
		}

		return null;
	}

	@Override
	public NBTTagCompound getConfigurationData(NBTTagCompound nbtTags)
	{
		nbtTags.setInteger("radius", this.radius);
		nbtTags.setInteger("minY", this.minY);
		nbtTags.setInteger("maxY", this.maxY);
		nbtTags.setBoolean("doEject", this.doEject);
		nbtTags.setBoolean("doPull", this.doPull);
		nbtTags.setBoolean("silkTouch", this.silkTouch);
		nbtTags.setBoolean("inverse", this.inverse);
		NBTTagList filterTags = new NBTTagList();

		for (MinerFilter filter : this.filters)
		{
			filterTags.appendTag(filter.write(new NBTTagCompound()));
		}

		if (filterTags.tagCount() != 0)
			nbtTags.setTag("filters", filterTags);

		return nbtTags;
	}

	@Override
	public void setConfigurationData(NBTTagCompound nbtTags)
	{
		this.radius = nbtTags.getInteger("radius");
		this.minY = nbtTags.getInteger("minY");
		this.maxY = nbtTags.getInteger("maxY");
		this.doEject = nbtTags.getBoolean("doEject");
		this.doPull = nbtTags.getBoolean("doPull");
		this.silkTouch = nbtTags.getBoolean("silkTouch");
		this.inverse = nbtTags.getBoolean("inverse");
		if (nbtTags.hasKey("filters"))
		{
			NBTTagList tagList = nbtTags.getTagList("filters", 10);

			for (int i = 0; i < tagList.tagCount(); ++i)
			{
				this.filters.add(MinerFilter.readFromNBT(tagList.getCompoundTagAt(i)));
			}
		}

	}

	@Override
	public String getDataType()
	{
		return this.getBlockType().getUnlocalizedName() + "." + this.fullName + ".name";
	}

	@Override
	public void writeSustainedData(ItemStack itemStack)
	{
		itemStack.stackTagCompound.setBoolean("hasMinerConfig", true);
		itemStack.stackTagCompound.setInteger("radius", this.radius);
		itemStack.stackTagCompound.setInteger("minY", this.minY);
		itemStack.stackTagCompound.setInteger("maxY", this.maxY);
		itemStack.stackTagCompound.setBoolean("doEject", this.doEject);
		itemStack.stackTagCompound.setBoolean("doPull", this.doPull);
		itemStack.stackTagCompound.setBoolean("silkTouch", this.silkTouch);
		itemStack.stackTagCompound.setBoolean("inverse", this.inverse);
		NBTTagList filterTags = new NBTTagList();

		for (MinerFilter filter : this.filters)
		{
			filterTags.appendTag(filter.write(new NBTTagCompound()));
		}

		if (filterTags.tagCount() != 0)
			itemStack.stackTagCompound.setTag("filters", filterTags);

	}

	@Override
	public void readSustainedData(ItemStack itemStack)
	{
		if (itemStack.stackTagCompound.hasKey("hasMinerConfig"))
		{
			this.radius = itemStack.stackTagCompound.getInteger("radius");
			this.minY = itemStack.stackTagCompound.getInteger("minY");
			this.maxY = itemStack.stackTagCompound.getInteger("maxY");
			this.doEject = itemStack.stackTagCompound.getBoolean("doEject");
			this.doPull = itemStack.stackTagCompound.getBoolean("doPull");
			this.silkTouch = itemStack.stackTagCompound.getBoolean("silkTouch");
			this.inverse = itemStack.stackTagCompound.getBoolean("inverse");
			if (itemStack.stackTagCompound.hasKey("filters"))
			{
				NBTTagList tagList = itemStack.stackTagCompound.getTagList("filters", 10);

				for (int i = 0; i < tagList.tagCount(); ++i)
				{
					this.filters.add(MinerFilter.readFromNBT(tagList.getCompoundTagAt(i)));
				}
			}
		}

	}

	@Override
	public void recalculateUpgradables(Upgrade upgrade)
	{
		super.recalculateUpgradables(upgrade);
		switch (upgrade)
		{
			case SPEED:
				this.delayLength = MekanismUtils.getTicks(this, this.BASE_DELAY);
			case ENERGY:
				this.energyUsage = MekanismUtils.getEnergyPerTick(this, this.BASE_ENERGY_USAGE);
				this.maxEnergy = MekanismUtils.getMaxEnergy(this, this.BASE_MAX_ENERGY);
			default:
		}
	}

	@Override
	public boolean canBoundReceiveEnergy(Coord4D coord, ForgeDirection side)
	{
		ForgeDirection left = MekanismUtils.getLeft(this.facing);
		ForgeDirection right = MekanismUtils.getRight(this.facing);
		return coord.equals(Coord4D.get(this).getFromSide(left)) ? side == left : coord.equals(Coord4D.get(this).getFromSide(right)) && side == right;
	}

	@Override
	public EnumSet<ForgeDirection> getConsumingSides()
	{
		return EnumSet.of(MekanismUtils.getLeft(this.facing), MekanismUtils.getRight(this.facing), ForgeDirection.DOWN);
	}

	@Override
	public TileComponentSecurity getSecurity()
	{
		return this.securityComponent;
	}
}
