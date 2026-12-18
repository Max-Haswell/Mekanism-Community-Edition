package mekanism.common.tile;

import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.api.MekanismConfig;
import mekanism.api.lasers.ILaserReceptor;
import mekanism.api.util.StackUtils;
import mekanism.common.LaserManager;
import mekanism.common.Mekanism;
import mekanism.common.network.PacketTileEntity;
import mekanism.common.security.ISecurityTile;
import mekanism.common.tile.component.TileComponentSecurity;
import mekanism.common.util.InventoryUtils;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MovingObjectPosition;
import net.minecraftforge.common.util.ForgeDirection;

import java.util.ArrayList;
import java.util.List;

public class TileEntityLaserTractorBeam extends TileEntityContainerBlock implements ILaserReceptor, ISecurityTile
{
	public static final double MAX_ENERGY = 5.0E9D;
	public double collectedEnergy = 0.0D;
	public double lastFired = 0.0D;
	public boolean on = false;
	public Coord4D digging;
	public double diggingProgress;
	public static int[] availableSlotIDs = InventoryUtils.getIntRange(0, 26);
	public TileComponentSecurity securityComponent = new TileComponentSecurity(this);

	public TileEntityLaserTractorBeam()
	{
		super("LaserTractorBeam");
		this.inventory = new ItemStack[27];
	}

	@Override
	public void receiveLaserEnergy(double energy, ForgeDirection side)
	{
		this.setEnergy(this.getEnergy() + energy);
	}

	@Override
	public boolean canLasersDig()
	{
		return false;
	}

	@Override
	public void onUpdate()
	{
		if (this.worldObj.isRemote)
		{
			if (this.on)
			{
				MovingObjectPosition mop = LaserManager.fireLaserClient(this, ForgeDirection.getOrientation(this.facing), this.lastFired, this.worldObj);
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
						this.diggingProgress += this.lastFired;
						if (this.diggingProgress < hardness * MekanismConfig.general.laserEnergyNeededPerHardness)
							Mekanism.proxy.addHitEffects(hitCoord, mop);
					}
				}
			}
		}
		else if (this.collectedEnergy > 0.0D)
		{
			double firing = this.collectedEnergy;
			if (!this.on || firing != this.lastFired)
			{
				this.on = true;
				this.lastFired = firing;
				Mekanism.packetHandler.sendToAllAround(new PacketTileEntity.TileEntityMessage(Coord4D.get(this), this.getNetworkedData(new ArrayList())), Coord4D.get(this).getTargetPoint(50.0D));
			}

			LaserManager.LaserInfo info = LaserManager.fireLaser(this, ForgeDirection.getOrientation(this.facing), firing, this.worldObj);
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
					this.diggingProgress += firing;
					if (this.diggingProgress >= hardness * MekanismConfig.general.laserEnergyNeededPerHardness)
					{
						// TODO gamerforEA add EntityPlayer parameter
						List<ItemStack> drops = LaserManager.breakBlock(this.fake.get(), hitCoord, false, this.worldObj);
						if (drops != null)
							this.receiveDrops(drops);

						this.diggingProgress = 0.0D;
					}
				}
			}

			this.setEnergy(this.getEnergy() - firing);
		}
		else if (this.on)
		{
			this.on = false;
			this.diggingProgress = 0.0D;
			Mekanism.packetHandler.sendToAllAround(new PacketTileEntity.TileEntityMessage(Coord4D.get(this), this.getNetworkedData(new ArrayList())), Coord4D.get(this).getTargetPoint(50.0D));
		}

	}

	public void setEnergy(double energy)
	{
		this.collectedEnergy = Math.max(0.0D, Math.min(energy, 5.0E9D));
	}

	public double getEnergy()
	{
		return this.collectedEnergy;
	}

	public void receiveDrops(List<ItemStack> drops)
	{
		label39:
		for (ItemStack drop : drops)
		{
			for (int i = 0; i < this.inventory.length; ++i)
			{
				if (this.inventory[i] == null)
				{
					this.inventory[i] = drop;
					continue label39;
				}

				ItemStack slot = this.inventory[i];
				if (StackUtils.equalsWildcardWithNBT(slot, drop))
				{
					int change = Math.min(drop.stackSize, slot.getMaxStackSize() - slot.stackSize);
					slot.stackSize += change;
					drop.stackSize -= change;
					if (drop.stackSize <= 0)
						continue label39;
				}
			}

			this.dropItem(drop);
		}

	}

	public void dropItem(ItemStack stack)
	{
		EntityItem item = new EntityItem(this.worldObj, this.xCoord + 0.5D, this.yCoord + 1, this.zCoord + 0.5D, stack);
		item.motionX = this.worldObj.rand.nextGaussian() * 0.05D;
		item.motionY = this.worldObj.rand.nextGaussian() * 0.05D + 0.2D;
		item.motionZ = this.worldObj.rand.nextGaussian() * 0.05D;
		item.delayBeforeCanPickup = 10;
		this.worldObj.spawnEntityInWorld(item);
	}

	@Override
	public boolean canInsertItem(int p_102007_1_, ItemStack p_102007_2_, int p_102007_3_)
	{
		return false;
	}

	@Override
	public int[] getAccessibleSlotsFromSide(int p_94128_1_)
	{
		return availableSlotIDs;
	}

	@Override
	public ArrayList getNetworkedData(ArrayList data)
	{
		super.getNetworkedData(data);
		data.add(this.on);
		data.add(this.collectedEnergy);
		data.add(this.lastFired);
		return data;
	}

	@Override
	public void handlePacketData(ByteBuf dataStream)
	{
		super.handlePacketData(dataStream);
		if (this.worldObj.isRemote)
		{
			this.on = dataStream.readBoolean();
			this.collectedEnergy = dataStream.readDouble();
			this.lastFired = dataStream.readDouble();
		}

	}

	@Override
	public TileComponentSecurity getSecurity()
	{
		return this.securityComponent;
	}
}
