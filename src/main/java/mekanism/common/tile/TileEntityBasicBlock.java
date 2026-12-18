package mekanism.common.tile;

import com.gamerforea.eventhelper.fake.FakePlayerContainer;
import com.gamerforea.mekanism.ModUtils;
import cpw.mods.fml.common.Optional.Interface;
import cpw.mods.fml.common.Optional.Method;
import ic2.api.tile.IWrenchable;
import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.api.MekanismConfig;
import mekanism.api.Range4D;
import mekanism.common.Mekanism;
import mekanism.common.base.IChunkLoadHandler;
import mekanism.common.base.ITileComponent;
import mekanism.common.base.ITileNetwork;
import mekanism.common.block.BlockMachine;
import mekanism.common.frequency.Frequency;
import mekanism.common.frequency.FrequencyManager;
import mekanism.common.frequency.IFrequencyHandler;
import mekanism.common.network.PacketDataRequest;
import mekanism.common.network.PacketTileEntity;
import mekanism.common.security.ISecurityTile;
import mekanism.common.util.MekanismUtils;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

@Interface(iface = "ic2.api.tile.IWrenchable", modid = "IC2")
public abstract class TileEntityBasicBlock extends TileEntity
		implements IWrenchable, ITileNetwork, IChunkLoadHandler, IFrequencyHandler
{
	public int facing;
	public int clientFacing;
	public HashSet<EntityPlayer> playersUsing = new HashSet();
	public int ticker;
	public boolean redstone = false;
	public boolean redstoneLastTick = false;
	public boolean doAutoSync = true;
	public List<ITileComponent> components = new ArrayList();

	// TODO gamerforEA code start
	public final FakePlayerContainer fake = ModUtils.NEXUS_FACTORY.wrapFake(this);
	// TODO gamerforEA code end

	@Override
	public void updateEntity()
	{
		if (!this.worldObj.isRemote && MekanismConfig.general.destroyDisabledBlocks)
		{
			BlockMachine.MachineType type = BlockMachine.MachineType.get(this.getBlockType(), this.getBlockMetadata());
			if (type != null && !type.isEnabled())
			{
				Mekanism.logger.info("[Mekanism] Destroying machine of type \'" + type.name + "\' at coords " + Coord4D.get(this) + " as according to config.");
				this.worldObj.setBlockToAir(this.xCoord, this.yCoord, this.zCoord);
				return;
			}
		}

		for (ITileComponent component : this.components)
		{
			component.tick();
		}

		this.onUpdate();

		if (!this.worldObj.isRemote && this.doAutoSync && this.playersUsing.size() > 0)
			for (EntityPlayer player : this.playersUsing)
			{
				Mekanism.packetHandler.sendTo(new PacketTileEntity.TileEntityMessage(Coord4D.get(this), this.getNetworkedData(new ArrayList())), (EntityPlayerMP) player);
			}

		++this.ticker;
		this.redstoneLastTick = this.redstone;
	}

	@Override
	public void onChunkLoad()
	{
		this.markDirty();
	}

	public void open(EntityPlayer player)
	{
		this.playersUsing.add(player);
	}

	public void close(EntityPlayer player)
	{
		this.playersUsing.remove(player);
	}

	@Override
	public void handlePacketData(ByteBuf dataStream)
	{
		if (this.worldObj.isRemote)
		{
			this.facing = dataStream.readInt();
			this.redstone = dataStream.readBoolean();
			if (this.clientFacing != this.facing)
			{
				MekanismUtils.updateBlock(this.worldObj, this.xCoord, this.yCoord, this.zCoord);
				this.worldObj.notifyBlocksOfNeighborChange(this.xCoord, this.yCoord, this.zCoord, this.worldObj.getBlock(this.xCoord, this.yCoord, this.zCoord));
				this.clientFacing = this.facing;
			}

			for (ITileComponent component : this.components)
			{
				component.read(dataStream);
			}
		}

	}

	@Override
	public ArrayList getNetworkedData(ArrayList data)
	{
		data.add(this.facing);
		data.add(this.redstone);

		for (ITileComponent component : this.components)
		{
			component.write(data);
		}

		return data;
	}

	@Override
	public void invalidate()
	{
		super.invalidate();

		for (ITileComponent component : this.components)
		{
			component.invalidate();
		}

	}

	@Override
	public void validate()
	{
		super.validate();
		if (this.worldObj.isRemote)
			Mekanism.packetHandler.sendToServer(new PacketDataRequest.DataRequestMessage(Coord4D.get(this)));

	}

	public abstract void onUpdate();

	@Override
	public void readFromNBT(NBTTagCompound nbtTags)
	{
		super.readFromNBT(nbtTags);
		this.facing = nbtTags.getInteger("facing");
		this.redstone = nbtTags.getBoolean("redstone");

		for (ITileComponent component : this.components)
		{
			component.read(nbtTags);
		}

		// TODO gamerforEA code start
		this.fake.readFromNBT(nbtTags);
		// TODO gamerforEA code end
	}

	@Override
	public void writeToNBT(NBTTagCompound nbtTags)
	{
		super.writeToNBT(nbtTags);
		nbtTags.setInteger("facing", this.facing);
		nbtTags.setBoolean("redstone", this.redstone);

		for (ITileComponent component : this.components)
		{
			component.write(nbtTags);
		}

		// TODO gamerforEA code start
		this.fake.writeToNBT(nbtTags);
		// TODO gamerforEA code end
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
		return (short) this.facing;
	}

	@Override
	public void setFacing(short direction)
	{
		if (this.canSetFacing(direction))
			this.facing = direction;

		if (this.facing != this.clientFacing && !this.worldObj.isRemote)
		{
			Mekanism.packetHandler.sendToReceivers(new PacketTileEntity.TileEntityMessage(Coord4D.get(this), this.getNetworkedData(new ArrayList())), new Range4D(Coord4D.get(this)));
			this.markDirty();
			this.clientFacing = this.facing;
		}

	}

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
		return this.getBlockType().getPickBlock(null, this.worldObj, this.xCoord, this.yCoord, this.zCoord, entityPlayer);
	}

	public boolean isPowered()
	{
		return this.redstone;
	}

	public boolean wasPowered()
	{
		return this.redstoneLastTick;
	}

	public void onPowerChange()
	{
	}

	public void onNeighborChange(Block block)
	{
		if (!this.worldObj.isRemote)
			this.updatePower();

	}

	private void updatePower()
	{
		boolean power = this.worldObj.isBlockIndirectlyGettingPowered(this.xCoord, this.yCoord, this.zCoord);
		if (this.redstone != power)
		{
			this.redstone = power;
			Mekanism.packetHandler.sendToReceivers(new PacketTileEntity.TileEntityMessage(Coord4D.get(this), this.getNetworkedData(new ArrayList())), new Range4D(Coord4D.get(this)));
			this.onPowerChange();
		}

	}

	public void onAdded()
	{
		this.updatePower();
	}

	@Override
	public Frequency getFrequency(FrequencyManager manager)
	{
		return manager == Mekanism.securityFrequencies && this instanceof ISecurityTile ? ((ISecurityTile) this).getSecurity().getFrequency() : null;
	}
}
