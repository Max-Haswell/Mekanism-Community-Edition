package mekanism.common.network;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import mekanism.common.Mekanism;
import mekanism.common.PacketHandler;
import mekanism.common.item.ItemJetpack;
import mekanism.common.item.ItemJetpack.JetpackMode;
import mekanism.common.network.PacketJetpackData.JetpackDataMessage;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public class PacketJetpackData implements IMessageHandler<JetpackDataMessage, IMessage>
{
	@Override
	public IMessage onMessage(JetpackDataMessage message, MessageContext context)
	{
		EntityPlayer player = PacketHandler.getPlayer(context);

		if (message.packetType == JetpackPacket.UPDATE)
		{
			/* TODO gamerforEA code replace, old code:
			if (message.value)
				Mekanism.jetpackOn.add(message.username);
			else
				Mekanism.jetpackOn.remove(message.username);

			if (!player.worldObj.isRemote)
				Mekanism.packetHandler.sendToDimension(new JetpackDataMessage(JetpackPacket.UPDATE, message.username, message.value), player.worldObj.provider.dimensionId); */
			if (!player.getCommandSenderName().equals(message.username))
				return null;

			boolean updated;
			if (message.value)
			{
				ItemStack stack = player.getEquipmentInSlot(3);
				if (stack == null || stack.stackSize <= 0)
					return null;

				Item item = stack.getItem();
				if (!(item instanceof ItemJetpack))
					return null;

				if (((ItemJetpack) item).getGas(stack) == null)
					return null;

				updated = Mekanism.jetpackOn.add(message.username);
			}
			else
				updated = Mekanism.jetpackOn.remove(message.username);

			if (updated && !player.worldObj.isRemote)
				Mekanism.packetHandler.sendToDimension(new JetpackDataMessage(JetpackPacket.UPDATE, message.username, message.value), player.worldObj.provider.dimensionId);
			// TODO gamerforEA code end
		}
		else if (message.packetType == JetpackPacket.MODE)
		{
			ItemStack stack = player.getEquipmentInSlot(3);
			if (stack != null)
			{
				Item item = stack.getItem();
				if (item instanceof ItemJetpack)
				{
					if (!message.value)
						((ItemJetpack) item).incrementMode(stack);
					else
						((ItemJetpack) item).setMode(stack, JetpackMode.DISABLED);
				}
			}
		}

		return null;
	}

	public static class JetpackDataMessage implements IMessage
	{
		public JetpackPacket packetType;

		public String username;
		public boolean value;

		public JetpackDataMessage()
		{
		}

		public JetpackDataMessage(JetpackPacket type, String name, boolean state)
		{
			this.packetType = type;
			this.value = state;

			if (this.packetType == JetpackPacket.UPDATE)
				this.username = name;
		}

		@Override
		public void toBytes(ByteBuf dataStream)
		{
			dataStream.writeInt(this.packetType.ordinal());

			if (this.packetType == JetpackPacket.MODE)
				dataStream.writeBoolean(this.value);
			else if (this.packetType == JetpackPacket.UPDATE)
			{
				PacketHandler.writeString(dataStream, this.username);
				dataStream.writeBoolean(this.value);
			}
			else if (this.packetType == JetpackPacket.FULL)
			{
				dataStream.writeInt(Mekanism.jetpackOn.size());

				synchronized (Mekanism.jetpackOn)
				{
					for (String username : Mekanism.jetpackOn)
					{
						PacketHandler.writeString(dataStream, username);
					}
				}
			}
		}

		@Override
		public void fromBytes(ByteBuf dataStream)
		{
			this.packetType = JetpackPacket.values()[dataStream.readInt()];

			if (this.packetType == JetpackPacket.MODE)
				this.value = dataStream.readBoolean();
			else if (this.packetType == JetpackPacket.UPDATE)
			{
				this.username = PacketHandler.readString(dataStream);
				this.value = dataStream.readBoolean();
			}
			else if (this.packetType == JetpackPacket.FULL)
			{
				Mekanism.jetpackOn.clear();

				int amount = dataStream.readInt();

				for (int i = 0; i < amount; i++)
				{
					Mekanism.jetpackOn.add(PacketHandler.readString(dataStream));
				}
			}
		}
	}

	public enum JetpackPacket
	{
		UPDATE,
		FULL,
		MODE
	}
}
