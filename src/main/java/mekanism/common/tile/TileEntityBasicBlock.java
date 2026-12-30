package mekanism.common.tile;

import ic2.api.tile.IWrenchable;
import io.netty.buffer.ByteBuf;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import mekanism.api.Coord4D;
import mekanism.api.MekanismConfig.general;
import mekanism.api.MekanismConfig.mekce_client;
import mekanism.api.Range4D;
import mekanism.common.Mekanism;
import mekanism.common.base.IActiveState;
import mekanism.common.base.IChunkLoadHandler;
import mekanism.common.base.ITileComponent;
import mekanism.common.base.ITileNetwork;
import mekanism.common.block.BlockMachine.MachineType;
import mekanism.common.frequency.Frequency;
import mekanism.common.frequency.FrequencyManager;
import mekanism.common.frequency.IFrequencyHandler;
import mekanism.common.network.PacketDataRequest.DataRequestMessage;
import mekanism.common.network.PacketTileEntity.TileEntityMessage;
import mekanism.common.security.ISecurityTile;
import mekanism.common.util.MekanismUtils;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.common.Optional.Interface;
import cpw.mods.fml.common.Optional.Method;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@Interface(iface = "ic2.api.tile.IWrenchable", modid = "IC2")
public abstract class TileEntityBasicBlock extends TileEntity implements IWrenchable, ITileNetwork, IChunkLoadHandler, IFrequencyHandler
{
	/** The direction this block is facing. */
	public int facing = ForgeDirection.NORTH.ordinal();

	public int clientFacing = facing;

	/** The players currently using this block. */
	public HashSet<EntityPlayer> playersUsing = new HashSet<EntityPlayer>();

	/** A timer used to send packets to clients. */
	public int ticker;

	public boolean redstone = false;
	public boolean redstoneLastTick = false;

	public boolean doAutoSync = true;

	/** Client only: ticks to wait before asking the server for this tile's data again, if the first answer never came. The wait doubles on every retry. */
	private static final int DATA_REQUEST_DELAY = 40;

	/** Client only: how many times the data is asked for again before giving up. */
	private static final int DATA_REQUEST_RETRIES = 5;

	/** Client only: how many retries (and recoveries) get written to the log per session, so a systemic problem can't flood it. */
	private static final int DATA_REQUEST_LOG_LIMIT = 5;

	private static int dataRequestsLogged = 0;

	/** Client only: whether a data message from the server has been applied to this tile entity yet. */
	private boolean hasServerData = false;

	private int dataRequestTimer = DATA_REQUEST_DELAY;

	private int dataRequestRetries = 0;

	public List<ITileComponent> components = new ArrayList<ITileComponent>();

	@Override
	@SideOnly(Side.CLIENT)
	public double getMaxRenderDistanceSquared()
	{
		double distance = Math.max(1, mekce_client.tesrGlobalRenderDistance);
		return distance * distance;
	}

	@Override
	public void updateEntity()
	{
		if(worldObj.isRemote)
		{
			retryDataRequest();
		}

		if(!worldObj.isRemote && general.destroyDisabledBlocks)
		{
			MachineType type = MachineType.get(getBlockType(), getBlockMetadata());
			
			if(type != null && !type.isEnabled())
			{
				Mekanism.logger.info("[Mekanism] Destroying machine of type '" + type.name + "' at coords " + Coord4D.get(this) + " as according to config.");
				worldObj.setBlockToAir(xCoord, yCoord, zCoord);
				return;
			}
		}
		
		for(ITileComponent component : components)
		{
			component.tick();
		}

		onUpdate();

		if(!worldObj.isRemote)
		{
			if(doAutoSync && playersUsing.size() > 0)
			{
				for(EntityPlayer player : playersUsing)
				{
					Mekanism.packetHandler.sendTo(new TileEntityMessage(Coord4D.get(this), getNetworkedData(new ArrayList())), (EntityPlayerMP)player);
				}
			}
		}

		ticker++;
		redstoneLastTick = redstone;
	}
	
	@Override
	public void onChunkLoad()
	{
		markDirty();
	}

	public void open(EntityPlayer player)
	{
		playersUsing.add(player);
	}

	public void close(EntityPlayer player)
	{
		playersUsing.remove(player);
	}

	@Override
	public void handlePacketData(ByteBuf dataStream)
	{
		if(worldObj.isRemote)
		{
			facing = dataStream.readInt();
			redstone = dataStream.readBoolean();
	
			if(clientFacing != facing)
			{
				MekanismUtils.updateBlock(worldObj, xCoord, yCoord, zCoord);
				worldObj.notifyBlocksOfNeighborChange(xCoord, yCoord, zCoord, worldObj.getBlock(xCoord, yCoord, zCoord));
				clientFacing = facing;
			}
	
			for(ITileComponent component : components)
			{
				component.read(dataStream);
			}

			markServerDataReceived();
		}
	}

	@Override
	public ArrayList getNetworkedData(ArrayList data)
	{
		data.add(facing);
		data.add(redstone);

		for(ITileComponent component : components)
		{
			component.write(data);
		}

		return data;
	}
	
	@Override
	public void invalidate()
	{
		super.invalidate();
		
		for(ITileComponent component : components)
		{
			component.invalidate();
		}
	}

	@Override
	public void validate()
	{
		super.validate();

		if(worldObj.isRemote)
		{
			resetDataRequest();
			Mekanism.packetHandler.sendToServer(new DataRequestMessage(Coord4D.get(this)));
		}
	}

	/**
	 * Client only: called once the full data of this tile entity has been received from the server. Subclasses that don't
	 * call {@link #handlePacketData(ByteBuf)} of this class for it have to call this themselves.
	 */
	public void markServerDataReceived()
	{
		if(worldObj != null && worldObj.isRemote)
		{
			if(!hasServerData)
			{
				if(dataRequestRetries > 0 && dataRequestsLogged < DATA_REQUEST_LOG_LIMIT)
				{
					dataRequestsLogged++;
					Mekanism.logger.info("[Mekanism] " + getClass().getSimpleName() + " at " + Coord4D.get(this) + " got its data from the server after asking " + (dataRequestRetries + 1) + " times.");
				}

				if(this instanceof IActiveState && !((IActiveState)this).renderUpdate())
				{
					// Blocks like the wind generator never ask for a re-render when their state changes, so one that was
					// compiled before this tile entity had its data would keep showing the default state. Ask once.
					worldObj.func_147479_m(xCoord, yCoord, zCoord);
				}
			}

			hasServerData = true;
		}
	}

	/**
	 * Client only: forgets what was received so far, because validating the tile entity asks the server for its data again.
	 */
	private void resetDataRequest()
	{
		hasServerData = false;
		dataRequestRetries = 0;

		// Spread the first retries of a freshly loaded chunk over a second or two instead of sending them all in one tick.
		dataRequestTimer = DATA_REQUEST_DELAY + (((xCoord * 31) ^ (yCoord * 17) ^ (zCoord * 13)) & 31);
	}

	/**
	 * Client only: the data of a tile entity is only requested once, when it is created. If that answer is lost or can't be applied
	 * the tile keeps its defaults (facing north, inactive, no energy) until something else happens to sync it, so ask again for a while.
	 */
	private void retryDataRequest()
	{
		if(hasServerData || dataRequestRetries >= DATA_REQUEST_RETRIES)
		{
			return;
		}

		if(--dataRequestTimer > 0)
		{
			return;
		}

		dataRequestRetries++;
		dataRequestTimer = DATA_REQUEST_DELAY << dataRequestRetries;

		if(dataRequestsLogged < DATA_REQUEST_LOG_LIMIT)
		{
			dataRequestsLogged++;
			Mekanism.logger.info("[Mekanism] " + getClass().getSimpleName() + " at " + Coord4D.get(this) + " has not received its data from the server yet, asking again (retry " + dataRequestRetries + " of " + DATA_REQUEST_RETRIES + ").");
		}

		Mekanism.packetHandler.sendToServer(new DataRequestMessage(Coord4D.get(this)));
	}

	/**
	 * Update call for machines. Use instead of updateEntity -- it's called every tick.
	 */
	public abstract void onUpdate();

	@Override
	public void readFromNBT(NBTTagCompound nbtTags)
	{
		super.readFromNBT(nbtTags);

		if(nbtTags.hasKey("facing"))
		{
			int savedFacing = nbtTags.getInteger("facing");
			if(savedFacing >= 0 && savedFacing < ForgeDirection.VALID_DIRECTIONS.length)
			{
				facing = savedFacing;
			}
		}

		redstone = nbtTags.getBoolean("redstone");

		for(ITileComponent component : components)
		{
			component.read(nbtTags);
		}
	}

	@Override
	public void writeToNBT(NBTTagCompound nbtTags)
	{
		super.writeToNBT(nbtTags);

		nbtTags.setInteger("facing", facing);
		nbtTags.setBoolean("redstone", redstone);

		for(ITileComponent component : components)
		{
			component.write(nbtTags);
		}
	}

	@Override
	@Method(modid = "IC2")
	public boolean wrenchCanSetFacing(EntityPlayer entityPlayer, int side)
	{
		return true;
	}

	@Override
	@Method(modid = "IC2")
	public short getFacing()
	{
		return (short)facing;
	}

	@Override
	public void setFacing(short direction)
	{
		if(canSetFacing(direction))
		{
			facing = direction;
		}

		if(!(facing == clientFacing || worldObj.isRemote))
		{
			Mekanism.packetHandler.sendToReceivers(new TileEntityMessage(Coord4D.get(this), getNetworkedData(new ArrayList())), new Range4D(Coord4D.get(this)));
			markDirty();
			clientFacing = facing;
		}
	}

	/**
	 * Whether or not this block's orientation can be changed to a specific direction. True by default.
	 * @param facing - facing to check
	 * @return if the block's orientation can be changed
	 */
	public boolean canSetFacing(int facing)
	{
		return true;
	}

	@Override
	@Method(modid = "IC2")
	public boolean wrenchCanRemove(EntityPlayer entityPlayer)
	{
		return true;
	}

	@Override
	@Method(modid = "IC2")
	public float getWrenchDropRate()
	{
		return 1.0F;
	}

	@Override
	@Method(modid = "IC2")
	public ItemStack getWrenchDrop(EntityPlayer entityPlayer)
	{
		return getBlockType().getPickBlock(null, worldObj, xCoord, yCoord, zCoord, entityPlayer);
	}

	public boolean isPowered()
	{
		return redstone;
	}

	public boolean wasPowered()
	{
		return redstoneLastTick;
	}
	
	public void onPowerChange() {}

	public void onNeighborChange(Block block)
	{
		if(!worldObj.isRemote)
		{
			updatePower();
		}
	}
	
	private void updatePower()
	{
		boolean power = worldObj.isBlockIndirectlyGettingPowered(xCoord, yCoord, zCoord);

		if(redstone != power)
		{
			redstone = power;
			Mekanism.packetHandler.sendToReceivers(new TileEntityMessage(Coord4D.get(this), getNetworkedData(new ArrayList())), new Range4D(Coord4D.get(this)));
		
			onPowerChange();
		}
	}
	
	/**
	 * Called when block is placed in world
	 */
	public void onAdded() 
	{
		updatePower();
	}
	
	@Override
	public Frequency getFrequency(FrequencyManager manager)
	{
		if(manager == Mekanism.securityFrequencies && this instanceof ISecurityTile)
		{
			return ((ISecurityTile)this).getSecurity().getFrequency();
		}
		
		return null;
	}
}
