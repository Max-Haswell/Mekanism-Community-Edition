package mekanism.common.multipart;

import codechicken.lib.data.MCDataInput;
import codechicken.lib.data.MCDataOutput;
import codechicken.lib.vec.Vector3;
import cofh.api.energy.IEnergyHandler;
import cofh.api.energy.IEnergyProvider;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import ic2.api.energy.tile.IEnergySource;
import mekanism.api.MekanismConfig.client;
import mekanism.api.MekanismConfig.general;
import mekanism.api.energy.EnergyStack;
import mekanism.api.energy.ICableOutputter;
import mekanism.api.energy.IStrictEnergyAcceptor;
import mekanism.api.energy.IStrictEnergyStorage;
import mekanism.api.transmitters.TransmissionType;
import mekanism.client.render.RenderPartTransmitter;
import mekanism.common.EnergyNetwork;
import mekanism.common.Tier;
import mekanism.common.Tier.BaseTier;
import mekanism.common.Tier.CableTier;
import mekanism.common.base.EnergyAcceptorWrapper;
import mekanism.common.util.CableUtils;
import mekanism.common.util.MekanismUtils;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;

import java.util.Collection;
import java.util.List;

public class PartUniversalCable extends PartTransmitter<EnergyAcceptorWrapper, EnergyNetwork>
		implements IStrictEnergyAcceptor, IEnergyHandler
{
	public Tier.CableTier tier;

	public static TransmitterIcons cableIcons = new TransmitterIcons(4, 8);

	public double currentPower = 0;
	public double lastWrite = 0;

	public EnergyStack buffer = new EnergyStack(0);

	public PartUniversalCable(Tier.CableTier cableTier)
	{
		this.tier = cableTier;
	}

	@Override
	public void update()
	{
		if (this.world().isRemote)
		{
			double targetPower = this.getTransmitter().hasTransmitterNetwork() ? this.getTransmitter().getTransmitterNetwork().clientEnergyScale : 0;
			if (Math.abs(this.currentPower - targetPower) > 0.01)
				this.currentPower = (9 * this.currentPower + targetPower) / 10;
		}
		else
		{
			this.updateShare();

			List<ForgeDirection> sides = this.getConnections(ConnectionType.PULL);

			if (!sides.isEmpty())
			{
				TileEntity[] connectedOutputters = CableUtils.getConnectedOutputters(this.tile());
				double canDraw = this.tier.cableCapacity / 10F;

				for (ForgeDirection side : sides)
				{
					if (connectedOutputters[side.ordinal()] != null)
					{
						TileEntity outputter = connectedOutputters[side.ordinal()];

						if (outputter instanceof ICableOutputter && outputter instanceof IStrictEnergyStorage)
						{
							if (((ICableOutputter) outputter).canOutputTo(side.getOpposite()))
							{
								double received = Math.min(((IStrictEnergyStorage) outputter).getEnergy(), canDraw);
								double toDraw = received;

								if (received > 0)
									toDraw -= this.takeEnergy(received, true);

								((IStrictEnergyStorage) outputter).setEnergy(((IStrictEnergyStorage) outputter).getEnergy() - toDraw);
							}
						}
						else if (MekanismUtils.useRF() && outputter instanceof IEnergyProvider)
						{
							double received = ((IEnergyProvider) outputter).extractEnergy(side.getOpposite(), (int) (canDraw * general.TO_TE), true) * general.FROM_TE;
							double toDraw = received;

							if (received > 0)
								toDraw -= this.takeEnergy(received, true);

							((IEnergyProvider) outputter).extractEnergy(side.getOpposite(), (int) (toDraw * general.TO_TE), false);
						}
						else if (MekanismUtils.useIC2() && outputter instanceof IEnergySource)
						{
							double received = Math.min(((IEnergySource) outputter).getOfferedEnergy() * general.FROM_IC2, canDraw);
							double toDraw = received;

							if (received > 0)
								toDraw -= this.takeEnergy(received, true);

							((IEnergySource) outputter).drawEnergy(toDraw * general.TO_IC2);
						}
					}
				}
			}
		}

		super.update();
	}

	@Override
	public void updateShare()
	{
		if (this.getTransmitter().hasTransmitterNetwork() && this.getTransmitter().getTransmitterNetworkSize() > 0)
		{
			double last = this.getSaveShare();

			if (last != this.lastWrite)
			{
				this.lastWrite = last;
				MekanismUtils.saveChunk(this.tile());
			}
		}
	}

	private double getSaveShare()
	{
		if (this.getTransmitter().hasTransmitterNetwork())
			return EnergyNetwork.round(this.getTransmitter().getTransmitterNetwork().buffer.amount * (1F / this.getTransmitter().getTransmitterNetwork().transmitters.size()));
		return this.buffer.amount;
	}

	@Override
	public TransmitterType getTransmitterType()
	{
		return this.tier.type;
	}

	@Override
	public void load(NBTTagCompound nbtTags)
	{
		super.load(nbtTags);

		this.buffer.amount = nbtTags.getDouble("cacheEnergy");
		if (this.buffer.amount < 0)
			this.buffer.amount = 0;
		this.tier = Tier.CableTier.values()[nbtTags.getInteger("tier")];
	}

	@Override
	public void save(NBTTagCompound nbtTags)
	{
		super.save(nbtTags);

		nbtTags.setDouble("cacheEnergy", this.lastWrite);
		nbtTags.setInteger("tier", this.tier.ordinal());
	}

	@Override
	public String getType()
	{
		return "mekanism:universal_cable_" + this.tier.name().toLowerCase();
	}

	public static void registerIcons(IIconRegister register)
	{
		cableIcons.registerCenterIcons(register, new String[] { "UniversalCableBasic", "UniversalCableAdvanced", "UniversalCableElite", "UniversalCableUltimate" });
		cableIcons.registerSideIcons(register, new String[] { "UniversalCableVerticalBasic", "UniversalCableVerticalAdvanced", "UniversalCableVerticalElite", "UniversalCableVerticalUltimate", "UniversalCableHorizontalBasic", "UniversalCableHorizontalAdvanced", "UniversalCableHorizontalElite", "UniversalCableHorizontalUltimate" });
	}

	@Override
	public IIcon getCenterIcon(boolean opaque)
	{
		return cableIcons.getCenterIcon(this.tier.ordinal());
	}

	@Override
	public IIcon getSideIcon(boolean opaque)
	{
		return cableIcons.getSideIcon(this.tier.ordinal());
	}

	@Override
	public IIcon getSideIconRotated(boolean opaque)
	{
		return cableIcons.getSideIcon(4 + this.tier.ordinal());
	}

	@Override
	public TransmissionType getTransmissionType()
	{
		return TransmissionType.ENERGY;
	}

	@Override
	public EnergyNetwork createNetworkByMerging(Collection<EnergyNetwork> networks)
	{
		return new EnergyNetwork(networks);
	}

	@Override
	public boolean isValidAcceptor(TileEntity acceptor, ForgeDirection side)
	{
		return CableUtils.isValidAcceptorOnSide(this.tile(), acceptor, side);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void renderDynamic(Vector3 pos, float frame, int pass)
	{
		if (pass == 0 && !client.opaqueTransmitters)
			RenderPartTransmitter.getInstance().renderContents(this, pos);
	}

	@Override
	public EnergyNetwork createNewNetwork()
	{
		return new EnergyNetwork();
	}

	@Override
	public void onChunkUnload()
	{
		this.takeShare();
		super.onChunkUnload();
	}

	@Override
	public Object getBuffer()
	{
		return this.buffer;
	}

	@Override
	public void takeShare()
	{
		if (this.getTransmitter().hasTransmitterNetwork())
		{
			this.getTransmitter().getTransmitterNetwork().buffer.amount -= this.lastWrite;
			this.buffer.amount = this.lastWrite;
		}
	}

	@Override
	public int receiveEnergy(ForgeDirection from, int maxReceive, boolean simulate)
	{
		// TODO gamerforEA code start
		if (maxReceive <= 0)
			return 0;
		// TODO gamerforEA code end

		if (this.canReceiveEnergy(from))
			return maxReceive - (int) Math.round(this.takeEnergy(maxReceive * general.FROM_TE, !simulate) * general.TO_TE);
		return 0;
	}

	@Override
	public int extractEnergy(ForgeDirection from, int maxExtract, boolean simulate)
	{
		return 0;
	}

	@Override
	public boolean canConnectEnergy(ForgeDirection from)
	{
		return this.canConnect(from);
	}

	@Override
	public int getEnergyStored(ForgeDirection from)
	{
		return (int) Math.round(this.getEnergy() * general.TO_TE);
	}

	@Override
	public int getMaxEnergyStored(ForgeDirection from)
	{
		return (int) Math.round(this.getMaxEnergy() * general.TO_TE);
	}

	@Override
	public int getCapacity()
	{
		return this.tier.cableCapacity;
	}

	@Override
	public double transferEnergyToAcceptor(ForgeDirection side, double amount)
	{
		if (!this.canReceiveEnergy(side))
			return 0;

		double toUse = Math.min(this.getMaxEnergy() - this.getEnergy(), amount);
		this.setEnergy(this.getEnergy() + toUse);

		return toUse;
	}

	@Override
	public boolean canReceiveEnergy(ForgeDirection side)
	{
		return this.getConnectionType(side) == ConnectionType.NORMAL;
	}

	@Override
	public double getMaxEnergy()
	{
		if (this.getTransmitter().hasTransmitterNetwork())
			return this.getTransmitter().getTransmitterNetwork().getCapacity();
		return this.getCapacity();
	}

	@Override
	public double getEnergy()
	{
		if (this.getTransmitter().hasTransmitterNetwork())
			return this.getTransmitter().getTransmitterNetwork().buffer.amount;
		return this.buffer.amount;
	}

	@Override
	public void setEnergy(double energy)
	{
		// TODO gamerforEA code start
		if (energy < 0)
			energy = 0;
		// TODO gamerforEA code end

		if (this.getTransmitter().hasTransmitterNetwork())
			this.getTransmitter().getTransmitterNetwork().buffer.amount = energy;
		else
			this.buffer.amount = energy;
	}

	public double takeEnergy(double energy, boolean doEmit)
	{
		// TODO gamerforEA code start
		if (energy <= 0)
			return 0;
		// TODO gamerforEA code end

		if (this.getTransmitter().hasTransmitterNetwork())
			return this.getTransmitter().getTransmitterNetwork().emit(energy, doEmit);

		double used = Math.min(this.getCapacity() - this.buffer.amount, energy);

		// TODO gamerforEA code start
		if (used <= 0)
			return 0;
		// TODO gamerforEA code end

		if (doEmit)
			this.buffer.amount += used;

		return energy - used;
	}

	@Override
	public EnergyAcceptorWrapper getCachedAcceptor(ForgeDirection side)
	{
		ConnectionType type = this.connectionTypes[side.ordinal()];

		if (type == ConnectionType.PULL || type == ConnectionType.NONE)
			return null;

		return connectionMapContainsSide(this.currentAcceptorConnections, side) ? EnergyAcceptorWrapper.get(this.cachedAcceptors[side.ordinal()]) : null;
	}

	@Override
	public boolean upgrade(int tierOrdinal)
	{
		if (this.tier.ordinal() < BaseTier.ULTIMATE.ordinal() && tierOrdinal == this.tier.ordinal() + 1)
		{
			this.tier = CableTier.values()[this.tier.ordinal() + 1];

			this.markDirtyTransmitters();
			this.sendDesc = true;

			return true;
		}

		return false;
	}

	@Override
	public void readDesc(MCDataInput packet)
	{
		this.tier = CableTier.values()[packet.readInt()];

		super.readDesc(packet);
	}

	@Override
	public void writeDesc(MCDataOutput packet)
	{
		packet.writeInt(this.tier.ordinal());

		super.writeDesc(packet);
	}
}
