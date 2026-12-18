package mekanism.common.tile;

import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.api.MekanismConfig;
import mekanism.api.energy.ICableOutputter;
import mekanism.api.energy.IStrictEnergyStorage;
import mekanism.api.lasers.ILaserReceptor;
import mekanism.common.LaserManager;
import mekanism.common.Mekanism;
import mekanism.common.base.IRedstoneControl;
import mekanism.common.integration.IComputerIntegration;
import mekanism.common.network.PacketTileEntity;
import mekanism.common.security.ISecurityTile;
import mekanism.common.tile.component.TileComponentSecurity;
import mekanism.common.util.LangUtils;
import mekanism.common.util.MekanismUtils;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraftforge.common.util.ForgeDirection;

import java.util.ArrayList;

public class TileEntityLaserAmplifier extends TileEntityContainerBlock
		implements ILaserReceptor, IRedstoneControl, ICableOutputter, IStrictEnergyStorage, IComputerIntegration,
		ISecurityTile
{
	public static final double MAX_ENERGY = 5.0E9D;
	public double collectedEnergy = 0.0D;
	public double lastFired = 0.0D;
	public double minThreshold = 0.0D;
	public double maxThreshold = 5.0E9D;
	public int ticks = 0;
	public int time = 0;
	public IRedstoneControl.RedstoneControl controlType = IRedstoneControl.RedstoneControl.DISABLED;
	public boolean on = false;
	public Coord4D digging;
	public double diggingProgress;
	public boolean emittingRedstone;
	public int currentRedstoneLevel;
	public TileEntityLaserAmplifier.RedstoneOutput outputMode = TileEntityLaserAmplifier.RedstoneOutput.OFF;
	public TileComponentSecurity securityComponent = new TileComponentSecurity(this);
	private static final String[] methods = { "getEnergy", "getMaxEnergy" };

	public TileEntityLaserAmplifier()
	{
		super("LaserAmplifier");
		this.inventory = new ItemStack[0];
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
		else
		{
			boolean prevRedstone = this.emittingRedstone;
			this.emittingRedstone = false;
			if (this.ticks < this.time)
				++this.ticks;
			else
				this.ticks = 0;

			if (this.toFire() <= 0.0D)
			{
				if (this.on)
				{
					this.on = false;
					this.diggingProgress = 0.0D;
					Mekanism.packetHandler.sendToAllAround(new PacketTileEntity.TileEntityMessage(Coord4D.get(this), this.getNetworkedData(new ArrayList())), Coord4D.get(this).getTargetPoint(50.0D));
				}
			}
			else
			{
				double firing = this.toFire();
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
							LaserManager.breakBlock(this.fake.get(), hitCoord, true, this.worldObj);

							this.diggingProgress = 0.0D;
						}
					}
				}

				this.emittingRedstone = info.foundEntity;
				this.setEnergy(this.getEnergy() - firing);
			}

			if (this.outputMode != TileEntityLaserAmplifier.RedstoneOutput.ENTITY_DETECTION)
				this.emittingRedstone = false;

			int newRedstoneLevel = this.getRedstoneLevel();
			if (newRedstoneLevel != this.currentRedstoneLevel)
			{
				this.markDirty();
				this.currentRedstoneLevel = newRedstoneLevel;
			}

			if (this.emittingRedstone != prevRedstone)
				this.worldObj.notifyBlocksOfNeighborChange(this.xCoord, this.yCoord, this.zCoord, this.getBlockType());
		}

	}

	@Override
	public void setEnergy(double energy)
	{
		this.collectedEnergy = Math.max(0.0D, Math.min(energy, 5.0E9D));
	}

	@Override
	public double getEnergy()
	{
		return this.collectedEnergy;
	}

	public boolean shouldFire()
	{
		return this.collectedEnergy >= this.minThreshold && this.ticks >= this.time && MekanismUtils.canFunction(this);
	}

	public double toFire()
	{
		return this.shouldFire() ? Math.min(this.collectedEnergy, this.maxThreshold) : 0.0D;
	}

	public int getRedstoneLevel()
	{
		if (this.outputMode != TileEntityLaserAmplifier.RedstoneOutput.ENERGY_CONTENTS)
			return 0;
		else
		{
			double fractionFull = this.getEnergy() / this.getMaxEnergy();
			return MathHelper.floor_float((float) (fractionFull * 14.0D)) + (fractionFull > 0.0D ? 1 : 0);
		}
	}

	@Override
	public ArrayList getNetworkedData(ArrayList data)
	{
		super.getNetworkedData(data);
		data.add(this.on);
		data.add(this.minThreshold);
		data.add(this.maxThreshold);
		data.add(this.time);
		data.add(this.collectedEnergy);
		data.add(this.lastFired);
		data.add(this.controlType.ordinal());
		data.add(this.emittingRedstone);
		data.add(this.outputMode.ordinal());
		return data;
	}

	@Override
	public void handlePacketData(ByteBuf dataStream)
	{
		if (!this.worldObj.isRemote)
			switch (dataStream.readInt())
			{
				case 0:
					this.minThreshold = Math.min(5.0E9D, MekanismUtils.convertToJoules(dataStream.readDouble()));
					break;
				case 1:
					this.maxThreshold = Math.min(5.0E9D, MekanismUtils.convertToJoules(dataStream.readDouble()));
					break;
				case 2:
					this.time = dataStream.readInt();
					break;
				case 3:
					this.outputMode = TileEntityLaserAmplifier.RedstoneOutput.values()[this.outputMode.ordinal() == TileEntityLaserAmplifier.RedstoneOutput.values().length - 1 ? 0 : this.outputMode.ordinal() + 1];
			}
		else
		{
			super.handlePacketData(dataStream);
			if (this.worldObj.isRemote)
			{
				this.on = dataStream.readBoolean();
				this.minThreshold = dataStream.readDouble();
				this.maxThreshold = dataStream.readDouble();
				this.time = dataStream.readInt();
				this.collectedEnergy = dataStream.readDouble();
				this.lastFired = dataStream.readDouble();
				this.controlType = IRedstoneControl.RedstoneControl.values()[dataStream.readInt()];
				this.emittingRedstone = dataStream.readBoolean();
				this.outputMode = TileEntityLaserAmplifier.RedstoneOutput.values()[dataStream.readInt()];
			}
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbtTags)
	{
		super.readFromNBT(nbtTags);
		this.on = nbtTags.getBoolean("on");
		this.minThreshold = nbtTags.getDouble("minThreshold");
		this.maxThreshold = nbtTags.getDouble("maxThreshold");
		this.time = nbtTags.getInteger("time");
		this.collectedEnergy = nbtTags.getDouble("collectedEnergy");
		this.lastFired = nbtTags.getDouble("lastFired");
		this.controlType = IRedstoneControl.RedstoneControl.values()[nbtTags.getInteger("controlType")];
		this.outputMode = TileEntityLaserAmplifier.RedstoneOutput.values()[nbtTags.getInteger("outputMode")];
	}

	@Override
	public void writeToNBT(NBTTagCompound nbtTags)
	{
		super.writeToNBT(nbtTags);
		nbtTags.setBoolean("on", this.on);
		nbtTags.setDouble("minThreshold", this.minThreshold);
		nbtTags.setDouble("maxThreshold", this.maxThreshold);
		nbtTags.setInteger("time", this.time);
		nbtTags.setDouble("collectedEnergy", this.collectedEnergy);
		nbtTags.setDouble("lastFired", this.lastFired);
		nbtTags.setInteger("controlType", this.controlType.ordinal());
		nbtTags.setInteger("outputMode", this.outputMode.ordinal());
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
	}

	@Override
	public boolean canPulse()
	{
		return true;
	}

	@Override
	public boolean canOutputTo(ForgeDirection side)
	{
		return true;
	}

	@Override
	public double getMaxEnergy()
	{
		return 5.0E9D;
	}

	@Override
	public String[] getMethods()
	{
		return methods;
	}

	@Override
	public Object[] invoke(int method, Object[] arguments) throws Exception
	{
		switch (method)
		{
			case 0:
				return new Object[] { this.getEnergy() };
			case 1:
				return new Object[] { this.getMaxEnergy() };
			default:
				throw new NoSuchMethodException();
		}
	}

	@Override
	public TileComponentSecurity getSecurity()
	{
		return this.securityComponent;
	}

	public enum RedstoneOutput
	{
		OFF("off"),
		ENTITY_DETECTION("entityDetection"),
		ENERGY_CONTENTS("energyContents");

		private String unlocalizedName;

		RedstoneOutput(String name)
		{
			this.unlocalizedName = name;
		}

		public String getName()
		{
			return LangUtils.localize("gui." + this.unlocalizedName);
		}
	}
}
