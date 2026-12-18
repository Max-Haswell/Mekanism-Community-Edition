package mekanism.common.network;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import mekanism.common.Mekanism;
import mekanism.common.PacketHandler;
import mekanism.common.entity.EntityRobit;
import mekanism.common.inventory.container.*;
import mekanism.common.network.PacketRobit.RobitMessage;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;

public class PacketRobit implements IMessageHandler<RobitMessage, IMessage>
{
	// TODO gamerforEA code start
	private static EntityRobit getOpenedRobit(EntityPlayer player)
	{
		if (player != null)
		{
			Container container = player.openContainer;
			if (container != null && container != player.inventoryContainer)
			{
				if (container instanceof ContainerRobitInventory)
					return ((ContainerRobitInventory) container).robit;
				if (container instanceof ContainerRobitMain)
					return ((ContainerRobitMain) container).getRobit();
				if (container instanceof ContainerRobitRepair)
					return ((ContainerRobitRepair) container).robit;
				if (container instanceof ContainerRobitSmelting)
					return ((ContainerRobitSmelting) container).robit;
				if (container instanceof ContainerRobitCrafting)
					return ((ContainerRobitCrafting) container).robit;
			}
		}
		return null;
	}
	// TODO gamerforEA code end

	@Override
	public IMessage onMessage(RobitMessage message, MessageContext context)
	{
		EntityPlayer player = PacketHandler.getPlayer(context);

		// TODO gamerforEA code start
		EntityRobit openedRobit = getOpenedRobit(player);
		if (openedRobit == null || openedRobit.getEntityId() != message.entityId)
			return null;
		// TODO gamerforEA code end

		if (message.activeType == RobitPacketType.GUI)
		{
			if (message.guiType == 0)
				player.openGui(Mekanism.instance, 21, player.worldObj, message.entityId, 0, 0);
			else if (message.guiType == 1)
				player.openGui(Mekanism.instance, 22, player.worldObj, message.entityId, 0, 0);
			else if (message.guiType == 2)
				player.openGui(Mekanism.instance, 23, player.worldObj, message.entityId, 0, 0);
			else if (message.guiType == 3)
				player.openGui(Mekanism.instance, 24, player.worldObj, message.entityId, 0, 0);
			else if (message.guiType == 4)
				player.openGui(Mekanism.instance, 25, player.worldObj, message.entityId, 0, 0);
		}
		else if (message.activeType == RobitPacketType.FOLLOW)
		{
			EntityRobit robit = (EntityRobit) player.worldObj.getEntityByID(message.entityId);

			if (robit != null)
				robit.setFollowing(!robit.getFollowing());
		}
		else if (message.activeType == RobitPacketType.NAME)
		{
			EntityRobit robit = (EntityRobit) player.worldObj.getEntityByID(message.entityId);

			if (robit != null)
				robit.setName(message.name);
		}
		else if (message.activeType == RobitPacketType.GO_HOME)
		{
			EntityRobit robit = (EntityRobit) player.worldObj.getEntityByID(message.entityId);

			if (robit != null)
				robit.goHome();
		}
		else if (message.activeType == RobitPacketType.DROP_PICKUP)
		{
			EntityRobit robit = (EntityRobit) player.worldObj.getEntityByID(message.entityId);

			if (robit != null)
				robit.setDropPickup(!robit.getDropPickup());
		}

		return null;
	}

	public static class RobitMessage implements IMessage
	{
		public RobitPacketType activeType;

		public int guiType;
		public int entityId;

		public String name;

		public RobitMessage()
		{
		}

		public RobitMessage(RobitPacketType type, int i1, int i2, String s)
		{
			this.activeType = type;

			switch (this.activeType)
			{
				case GUI:
					this.guiType = i1;
					this.entityId = i2;
					break;
				case FOLLOW:
					this.entityId = i1;
					break;
				case NAME:
					this.name = s;
					this.entityId = i1;
					break;
				case GO_HOME:
					this.entityId = i1;
					break;
				case DROP_PICKUP:
					this.entityId = i1;
					break;
			}
		}

		@Override
		public void toBytes(ByteBuf dataStream)
		{
			dataStream.writeInt(this.activeType.ordinal());

			switch (this.activeType)
			{
				case GUI:
					dataStream.writeInt(this.guiType);
					dataStream.writeInt(this.entityId);
					break;
				case FOLLOW:
					dataStream.writeInt(this.entityId);
					break;
				case NAME:
					PacketHandler.writeString(dataStream, this.name);
					dataStream.writeInt(this.entityId);
					break;
				case GO_HOME:
					dataStream.writeInt(this.entityId);
					break;
				case DROP_PICKUP:
					dataStream.writeInt(this.entityId);
					break;
			}
		}

		@Override
		public void fromBytes(ByteBuf dataStream)
		{
			this.activeType = RobitPacketType.values()[dataStream.readInt()];

			if (this.activeType == RobitPacketType.GUI)
			{
				this.guiType = dataStream.readInt();
				this.entityId = dataStream.readInt();
			}
			else if (this.activeType == RobitPacketType.FOLLOW)
				this.entityId = dataStream.readInt();
			else if (this.activeType == RobitPacketType.NAME)
			{
				this.name = PacketHandler.readString(dataStream);
				this.entityId = dataStream.readInt();
			}
			else if (this.activeType == RobitPacketType.GO_HOME)
				this.entityId = dataStream.readInt();
			else if (this.activeType == RobitPacketType.DROP_PICKUP)
				this.entityId = dataStream.readInt();
		}
	}

	public enum RobitPacketType
	{
		GUI,
		FOLLOW,
		NAME,
		GO_HOME,
		DROP_PICKUP
	}
}
