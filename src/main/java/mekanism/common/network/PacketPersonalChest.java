package mekanism.common.network;

import com.gamerforea.mekanism.EventConfig;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.common.Mekanism;
import mekanism.common.PacketHandler;
import mekanism.common.block.BlockMachine;
import mekanism.common.inventory.InventoryPersonalChest;
import mekanism.common.network.PacketPersonalChest.PersonalChestMessage;
import mekanism.common.tile.TileEntityPersonalChest;
import mekanism.common.util.MekanismUtils;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;

public class PacketPersonalChest implements IMessageHandler<PersonalChestMessage, IMessage>
{
	@Override
	public IMessage onMessage(PersonalChestMessage message, MessageContext context)
	{
		EntityPlayer player = PacketHandler.getPlayer(context);

		// TODO gamerforEA add condition [1]
		if (!EventConfig.paranoidNetwork && message.packetType == PersonalChestPacketType.SERVER_OPEN)
			try
			{
				if (message.isBlock)
				{
					TileEntityPersonalChest tileEntity = (TileEntityPersonalChest) message.coord4D.getTileEntity(player.worldObj);
					MekanismUtils.openPersonalChestGui((EntityPlayerMP) player, tileEntity, null, true);
				}
				else
				{
					ItemStack stack = player.getCurrentEquippedItem();

					if (BlockMachine.MachineType.get(stack) == BlockMachine.MachineType.PERSONAL_CHEST)
					{
						InventoryPersonalChest inventory = new InventoryPersonalChest(player);
						MekanismUtils.openPersonalChestGui((EntityPlayerMP) player, null, inventory, false);
					}
				}
			}
			catch (Exception e)
			{
				Mekanism.logger.error("Error while handling electric chest open packet.");
				e.printStackTrace();
			}
		else if (message.packetType == PersonalChestPacketType.CLIENT_OPEN)
			try
			{
				int x = message.coord4D != null ? message.coord4D.xCoord : 0;
				int y = message.coord4D != null ? message.coord4D.yCoord : 0;
				int z = message.coord4D != null ? message.coord4D.zCoord : 0;

				Mekanism.proxy.openPersonalChest(player, message.guiType, message.windowId, message.isBlock, x, y, z);
			}
			catch (Exception e)
			{
				Mekanism.logger.error("Error while handling electric chest open packet.");
				e.printStackTrace();
			}

		return null;
	}

	public static class PersonalChestMessage implements IMessage
	{
		public PersonalChestPacketType packetType;

		public boolean isBlock;

		public int guiType;
		public int windowId;

		public Coord4D coord4D;

		public PersonalChestMessage()
		{
		}

		//This is a really messy implementation...
		public PersonalChestMessage(PersonalChestPacketType type, boolean b1, int i1, int i2, Coord4D c1)
		{
			this.packetType = type;

			switch (this.packetType)
			{
				case CLIENT_OPEN:
					this.guiType = i1;
					this.windowId = i2;
					this.isBlock = b1;

					if (this.isBlock)
						this.coord4D = c1;

					break;
				case SERVER_OPEN:
					this.isBlock = b1;

					if (this.isBlock)
						this.coord4D = c1;

					break;
			}
		}

		@Override
		public void toBytes(ByteBuf dataStream)
		{
			dataStream.writeInt(this.packetType.ordinal());

			switch (this.packetType)
			{
				case CLIENT_OPEN:
					dataStream.writeInt(this.guiType);
					dataStream.writeInt(this.windowId);
					dataStream.writeBoolean(this.isBlock);

					if (this.isBlock)
					{
						dataStream.writeInt(this.coord4D.xCoord);
						dataStream.writeInt(this.coord4D.yCoord);
						dataStream.writeInt(this.coord4D.zCoord);
						dataStream.writeInt(this.coord4D.dimensionId);
					}

					break;
				case SERVER_OPEN:
					dataStream.writeBoolean(this.isBlock);

					if (this.isBlock)
					{
						dataStream.writeInt(this.coord4D.xCoord);
						dataStream.writeInt(this.coord4D.yCoord);
						dataStream.writeInt(this.coord4D.zCoord);
						dataStream.writeInt(this.coord4D.dimensionId);
					}

					break;
			}
		}

		@Override
		public void fromBytes(ByteBuf dataStream)
		{
			this.packetType = PersonalChestPacketType.values()[dataStream.readInt()];

			if (this.packetType == PersonalChestPacketType.SERVER_OPEN)
			{
				this.isBlock = dataStream.readBoolean();

				if (this.isBlock)
					this.coord4D = new Coord4D(dataStream.readInt(), dataStream.readInt(), dataStream.readInt(), dataStream.readInt());
			}
			else if (this.packetType == PersonalChestPacketType.CLIENT_OPEN)
			{
				this.guiType = dataStream.readInt();
				this.windowId = dataStream.readInt();
				this.isBlock = dataStream.readBoolean();

				if (this.isBlock)
					this.coord4D = new Coord4D(dataStream.readInt(), dataStream.readInt(), dataStream.readInt(), dataStream.readInt());
			}
		}
	}

	public enum PersonalChestPacketType
	{
		CLIENT_OPEN,
		SERVER_OPEN
	}
}
