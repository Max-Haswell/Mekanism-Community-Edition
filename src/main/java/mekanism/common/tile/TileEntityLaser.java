package mekanism.common.tile;

import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.api.MekanismConfig;
import mekanism.api.Range4D;
import mekanism.api.lasers.ILaserReceptor;
import mekanism.common.LaserManager;
import mekanism.common.Mekanism;
import mekanism.common.base.IActiveState;
import mekanism.common.network.PacketTileEntity;
import mekanism.common.util.MekanismUtils;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MovingObjectPosition;
import net.minecraftforge.common.util.ForgeDirection;

import java.util.ArrayList;
import java.util.EnumSet;

public class TileEntityLaser extends TileEntityNoisyElectricBlock implements IActiveState
{
	public Coord4D digging;
	public double diggingProgress;
	public boolean isActive;
	public boolean clientActive;

	public TileEntityLaser()
	{
		super("machine.laser", "Laser", 2.0D * MekanismConfig.usage.laserUsage);
		this.inventory = new ItemStack[0];
	}

	@Override
	public void onUpdate()
	{
		super.onUpdate();
		if (this.worldObj.isRemote)
		{
			if (this.isActive)
			{
				MovingObjectPosition mop = LaserManager.fireLaserClient(this, ForgeDirection.getOrientation(this.facing), MekanismConfig.usage.laserUsage, this.worldObj);
				Coord4D hitCoord = mop == null ? null : new Coord4D(mop.blockX, mop.blockY, mop.blockZ, this.worldObj.provider.dimensionId);
				if (hitCoord == null || !hitCoord.equals(this.digging))
				{
					this.digging = hitCoord;
					this.diggingProgress = 0.0D;
				}

				if (hitCoord != null)
				{
					Block blockHit = hitCoord.getBlock(this.worldObj);
					TileEntity tileHit = hitCoord.getTileEntity(this.worldObj);
					float hardness = blockHit.getBlockHardness(this.worldObj, hitCoord.xCoord, hitCoord.yCoord, hitCoord.zCoord);
					if (hardness >= 0.0F && (!(tileHit instanceof ILaserReceptor) || ((ILaserReceptor) tileHit).canLasersDig()))
					{
						this.diggingProgress += MekanismConfig.usage.laserUsage;
						if (this.diggingProgress < hardness * MekanismConfig.general.laserEnergyNeededPerHardness)
							Mekanism.proxy.addHitEffects(hitCoord, mop);
					}
				}
			}
		}
		else if (this.getEnergy() >= MekanismConfig.usage.laserUsage)
		{
			this.setActive(true);
			LaserManager.LaserInfo info = LaserManager.fireLaser(this, ForgeDirection.getOrientation(this.facing), MekanismConfig.usage.laserUsage, this.worldObj);
			Coord4D hitCoord = info.movingPos == null ? null : new Coord4D(info.movingPos.blockX, info.movingPos.blockY, info.movingPos.blockZ, this.worldObj.provider.dimensionId);
			if (hitCoord == null || !hitCoord.equals(this.digging))
			{
				this.digging = hitCoord;
				this.diggingProgress = 0.0D;
			}

			if (hitCoord != null)
			{
				Block blockHit = hitCoord.getBlock(this.worldObj);
				TileEntity tileHit = hitCoord.getTileEntity(this.worldObj);
				float hardness = blockHit.getBlockHardness(this.worldObj, hitCoord.xCoord, hitCoord.yCoord, hitCoord.zCoord);
				if (hardness >= 0.0F && (!(tileHit instanceof ILaserReceptor) || ((ILaserReceptor) tileHit).canLasersDig()))
				{
					this.diggingProgress += MekanismConfig.usage.laserUsage;
					if (this.diggingProgress >= hardness * MekanismConfig.general.laserEnergyNeededPerHardness)
					{
						// TODO gamerforEA add EntityPlayer parameter
						LaserManager.breakBlock(this.fake.get(), hitCoord, true, this.worldObj);

						this.diggingProgress = 0.0D;
					}
				}
			}

			this.setEnergy(this.getEnergy() - MekanismConfig.usage.laserUsage);
		}
		else
		{
			this.setActive(false);
			this.diggingProgress = 0.0D;
		}

	}

	@Override
	public EnumSet<ForgeDirection> getConsumingSides()
	{
		return EnumSet.of(ForgeDirection.getOrientation(this.facing).getOpposite());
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
	public ArrayList getNetworkedData(ArrayList data)
	{
		super.getNetworkedData(data);
		data.add(this.isActive);
		return data;
	}

	@Override
	public void handlePacketData(ByteBuf dataStream)
	{
		super.handlePacketData(dataStream);
		if (this.worldObj.isRemote)
		{
			this.isActive = dataStream.readBoolean();
			MekanismUtils.updateBlock(this.worldObj, this.xCoord, this.yCoord, this.zCoord);
		}

	}

	@Override
	public void readFromNBT(NBTTagCompound nbtTags)
	{
		super.readFromNBT(nbtTags);
		this.isActive = nbtTags.getBoolean("isActive");
	}

	@Override
	public void writeToNBT(NBTTagCompound nbtTags)
	{
		super.writeToNBT(nbtTags);
		nbtTags.setBoolean("isActive", this.isActive);
	}
}
