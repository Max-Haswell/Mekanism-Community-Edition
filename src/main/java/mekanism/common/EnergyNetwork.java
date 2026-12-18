package mekanism.common;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.Event;
import mekanism.api.Coord4D;
import mekanism.api.energy.EnergyStack;
import mekanism.api.transmitters.DynamicNetwork;
import mekanism.api.transmitters.IGridTransmitter;
import mekanism.common.base.EnergyAcceptorWrapper;
import mekanism.common.util.MekanismUtils;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;

import java.util.*;

public class EnergyNetwork extends DynamicNetwork<EnergyAcceptorWrapper, EnergyNetwork>
{
	private double lastPowerScale = 0;
	private double joulesTransmitted = 0;
	private double jouleBufferLastTick = 0;

	public double clientEnergyScale = 0;

	public EnergyStack buffer = new EnergyStack(0);

	public EnergyNetwork()
	{
	}

	public EnergyNetwork(Collection<EnergyNetwork> networks)
	{
		for (EnergyNetwork net : networks)
		{
			if (net != null)
			{
				if (net.jouleBufferLastTick > this.jouleBufferLastTick || net.clientEnergyScale > this.clientEnergyScale)
				{
					this.clientEnergyScale = net.clientEnergyScale;
					this.jouleBufferLastTick = net.jouleBufferLastTick;
					this.joulesTransmitted = net.joulesTransmitted;
					this.lastPowerScale = net.lastPowerScale;
				}

				this.buffer.amount += net.buffer.amount;

				this.adoptTransmittersAndAcceptorsFrom(net);
				net.deregister();
			}
		}

		this.register();
	}

	public static double round(double d)
	{
		return Math.round(d * 10000) / 10000;
	}

	@Override
	public void absorbBuffer(IGridTransmitter<EnergyAcceptorWrapper, EnergyNetwork> transmitter)
	{
		EnergyStack energy = (EnergyStack) transmitter.getBuffer();
		this.buffer.amount += energy.amount;
		energy.amount = 0;
	}

	@Override
	public void clampBuffer()
	{
		if (this.buffer.amount > this.getCapacity())
			this.buffer.amount = this.getCapacity();

		if (this.buffer.amount < 0)
			this.buffer.amount = 0;
	}

	@Override
	protected void updateMeanCapacity()
	{
		int numCables = this.transmitters.size();
		double reciprocalSum = 0;

		for (IGridTransmitter<EnergyAcceptorWrapper, EnergyNetwork> cable : this.transmitters)
		{
			reciprocalSum += 1.0 / (double) cable.getCapacity();
		}

		this.meanCapacity = (double) numCables / reciprocalSum;
	}

	public double getEnergyNeeded()
	{
		if (FMLCommonHandler.instance().getEffectiveSide().isClient())
			return 0;

		return this.getCapacity() - this.buffer.amount;
	}

	public double tickEmit(double energyToSend)
	{
		if (FMLCommonHandler.instance().getEffectiveSide().isClient())
			return 0;

		double sent = 0;
		boolean tryAgain;
		int i = 0;

		do
		{
			double prev = sent;
			sent += this.doEmit(energyToSend - sent);

			tryAgain = energyToSend - sent > 0 && sent - prev > 0 && i < 100;

			i++;
		}
		while (tryAgain);

		this.joulesTransmitted = sent;

		return sent;
	}

	public double emit(double energyToSend, boolean doEmit)
	{
		// TODO gamerforEA code start
		if (energyToSend <= 0)
			return 0;
		// TODO gamerforEA code end

		double toUse = Math.min(this.getEnergyNeeded(), energyToSend);

		// TODO gamerforEA code start
		if (toUse <= 0)
			return 0;
		// TODO gamerforEA code end

		if (doEmit)
			this.buffer.amount += toUse;

		return energyToSend - toUse;
	}

	/**
	 * @return sent
	 */
	public double doEmit(double energyToSend)
	{
		double sent = 0;

		List<EnergyAcceptorWrapper> availableAcceptors = new ArrayList<>(this.getAcceptors(null));
		if (!availableAcceptors.isEmpty())
		{
			Collections.shuffle(availableAcceptors);
			int divider = availableAcceptors.size();
			double remaining = energyToSend % divider;
			double sending = (energyToSend - remaining) / divider;

			for (EnergyAcceptorWrapper acceptor : availableAcceptors)
			{
				double currentSending = sending + remaining;
				EnumSet<ForgeDirection> sides = this.acceptorDirections.get(acceptor.coord);

				if (sides == null || sides.isEmpty())
					continue;

				for (ForgeDirection side : sides)
				{
					double prev = sent;

					sent += acceptor.transferEnergyToAcceptor(side, currentSending);

					if (sent > prev)
						break;
				}
			}
		}

		return sent;
	}

	@Override
	public Set<EnergyAcceptorWrapper> getAcceptors(Object data)
	{
		Set<EnergyAcceptorWrapper> toReturn = new HashSet<>();

		if (FMLCommonHandler.instance().getEffectiveSide().isClient())
			return toReturn;

		for (Coord4D coord : this.possibleAcceptors.keySet())
		{
			EnumSet<ForgeDirection> sides = this.acceptorDirections.get(coord);

			if (sides == null || sides.isEmpty())
				continue;

			TileEntity tile = coord.getTileEntity(this.getWorld());
			EnergyAcceptorWrapper acceptor = EnergyAcceptorWrapper.get(tile);

			if (acceptor != null)
				for (ForgeDirection side : sides)
				{
					if (acceptor.canReceiveEnergy(side) && acceptor.needsEnergy(side))
					{
						toReturn.add(acceptor);
						break;
					}
				}
		}

		return toReturn;
	}

	public static class EnergyTransferEvent extends Event
	{
		public final EnergyNetwork energyNetwork;

		public final double power;

		public EnergyTransferEvent(EnergyNetwork network, double currentPower)
		{
			this.energyNetwork = network;
			this.power = currentPower;
		}
	}

	@Override
	public String toString()
	{
		return "[EnergyNetwork] " + this.transmitters.size() + " transmitters, " + this.possibleAcceptors.size() + " acceptors.";
	}

	@Override
	public void onUpdate()
	{
		super.onUpdate();

		this.clearJoulesTransmitted();

		double currentPowerScale = this.getPowerScale();

		if (FMLCommonHandler.instance().getEffectiveSide().isServer())
		{
			if (Math.abs(currentPowerScale - this.lastPowerScale) > 0.01 || currentPowerScale != this.lastPowerScale && (currentPowerScale == 0 || currentPowerScale == 1))
				this.needsUpdate = true;

			if (this.needsUpdate)
			{
				MinecraftForge.EVENT_BUS.post(new EnergyTransferEvent(this, currentPowerScale));
				this.lastPowerScale = currentPowerScale;
				this.needsUpdate = false;
			}

			if (this.buffer.amount > 0)
			{
				this.buffer.amount -= this.tickEmit(this.buffer.amount);

				// TODO gamerforEA code start
				if (this.buffer.amount < 0)
					this.buffer.amount = 0;
				// TODO gamerforEA code end
			}
		}
	}

	public double getPowerScale()
	{
		return Math.max(this.jouleBufferLastTick == 0 ? 0 : Math.min(Math.ceil(Math.log10(this.getPower()) * 2) / 10, 1), this.getCapacity() == 0 ? 0 : this.buffer.amount / this.getCapacity());
	}

	public void clearJoulesTransmitted()
	{
		this.jouleBufferLastTick = this.buffer.amount;
		this.joulesTransmitted = 0;
	}

	public double getPower()
	{
		return this.jouleBufferLastTick * 20;
	}

	@Override
	public String getNeededInfo()
	{
		return MekanismUtils.getEnergyDisplay(this.getEnergyNeeded());
	}

	@Override
	public String getStoredInfo()
	{
		return MekanismUtils.getEnergyDisplay(this.buffer.amount);
	}

	@Override
	public String getFlowInfo()
	{
		return MekanismUtils.getEnergyDisplay(this.joulesTransmitted) + "/t";
	}
}
