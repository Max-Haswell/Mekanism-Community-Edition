package mekanism.common.network;

import com.gamerforea.mekanism.EventConfig;
import com.gamerforea.mekanism.ModUtils;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.client.gui.*;
import mekanism.common.Mekanism;
import mekanism.common.PacketHandler;
import mekanism.common.inventory.container.ContainerDigitalMiner;
import mekanism.common.inventory.container.ContainerFilter;
import mekanism.common.inventory.container.ContainerNull;
import mekanism.common.network.PacketDigitalMinerGui.DigitalMinerGuiMessage;
import mekanism.common.network.PacketTileEntity.TileEntityMessage;
import mekanism.common.tile.TileEntityContainerBlock;
import mekanism.common.tile.TileEntityDigitalMiner;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import java.util.ArrayList;

public class PacketDigitalMinerGui implements IMessageHandler<DigitalMinerGuiMessage, IMessage>
{
	@Override
	public IMessage onMessage(DigitalMinerGuiMessage message, MessageContext context)
	{
		EntityPlayer player = PacketHandler.getPlayer(context);

		if (!player.worldObj.isRemote)
		{
			/* TODO gamerforEA code replace, old code:
			World world = FMLCommonHandler.instance().getMinecraftServerInstance().worldServerForDimension(message.coord4D.dimensionId);
			if (world != null && message.coord4D.getTileEntity(world) instanceof TileEntityDigitalMiner)
				DigitalMinerGuiMessage.openServerGui(message.packetType, message.guiType, world, (EntityPlayerMP) player, message.coord4D, message.index); */
			World world = player.worldObj;
			if (world.provider.dimensionId != message.coord4D.dimensionId)
				return null;

			if (EventConfig.paranoidNetwork)
			{
				TileEntity openedTile = ModUtils.getOpenedTile(player);
				if (!(openedTile instanceof TileEntityDigitalMiner))
					return null;
				if (openedTile.xCoord != message.coord4D.xCoord || openedTile.yCoord != message.coord4D.yCoord || openedTile.zCoord != message.coord4D.zCoord)
					return null;
			}
			else
			{
				if (!message.coord4D.exists(world))
					return null;
				if (!(message.coord4D.getTileEntity(world) instanceof TileEntityDigitalMiner))
					return null;
			}

			DigitalMinerGuiMessage.openServerGui(message.packetType, message.guiType, world, (EntityPlayerMP) player, message.coord4D, message.index);
			// TODO gamerforEA code end
		}
		else if (message.coord4D.getTileEntity(player.worldObj) instanceof TileEntityDigitalMiner)
			try
			{
				if (message.packetType == MinerGuiPacket.CLIENT)
					FMLCommonHandler.instance().showGuiScreen(DigitalMinerGuiMessage.getGui(message.packetType, message.guiType, player, player.worldObj, message.coord4D.xCoord, message.coord4D.yCoord, message.coord4D.zCoord, -1));
				else if (message.packetType == MinerGuiPacket.CLIENT_INDEX)
					FMLCommonHandler.instance().showGuiScreen(DigitalMinerGuiMessage.getGui(message.packetType, message.guiType, player, player.worldObj, message.coord4D.xCoord, message.coord4D.yCoord, message.coord4D.zCoord, message.index));

				player.openContainer.windowId = message.windowId;
			}
			catch (Exception e)
			{
				e.printStackTrace();
			}

		return null;
	}

	public static class DigitalMinerGuiMessage implements IMessage
	{
		public Coord4D coord4D;

		public MinerGuiPacket packetType;

		public int guiType;

		public int windowId = -1;

		public int index = -1;

		public DigitalMinerGuiMessage()
		{
		}

		public DigitalMinerGuiMessage(MinerGuiPacket type, Coord4D coord, int guiID, int extra, int extra2)
		{
			this.packetType = type;

			this.coord4D = coord;
			this.guiType = guiID;

			if (this.packetType == MinerGuiPacket.CLIENT)
				this.windowId = extra;
			else if (this.packetType == MinerGuiPacket.SERVER_INDEX)
				this.index = extra;
			else if (this.packetType == MinerGuiPacket.CLIENT_INDEX)
			{
				this.windowId = extra;
				this.index = extra2;
			}
		}

		public static void openServerGui(MinerGuiPacket t, int guiType, World world, EntityPlayerMP playerMP, Coord4D obj, int i)
		{
			Container container = null;

			playerMP.closeContainer();

			if (guiType == 0)
				container = new ContainerNull(playerMP, (TileEntityContainerBlock) obj.getTileEntity(world));
			else if (guiType == 4)
				container = new ContainerDigitalMiner(playerMP.inventory, (TileEntityDigitalMiner) obj.getTileEntity(world));
			else if (guiType == 5)
				container = new ContainerNull(playerMP, (TileEntityContainerBlock) obj.getTileEntity(world));
			else if (guiType == 1 || guiType == 2 || guiType == 3 || guiType == 6)
				container = new ContainerFilter(playerMP.inventory, (TileEntityContainerBlock) obj.getTileEntity(world));

			playerMP.getNextWindowId();
			int window = playerMP.currentWindowId;

			if (t == MinerGuiPacket.SERVER)
				Mekanism.packetHandler.sendTo(new DigitalMinerGuiMessage(MinerGuiPacket.CLIENT, obj, guiType, window, 0), playerMP);
			else if (t == MinerGuiPacket.SERVER_INDEX)
				Mekanism.packetHandler.sendTo(new DigitalMinerGuiMessage(MinerGuiPacket.CLIENT_INDEX, obj, guiType, window, i), playerMP);

			playerMP.openContainer = container;
			playerMP.openContainer.windowId = window;
			playerMP.openContainer.addCraftingToCrafters(playerMP);

			if (guiType == 0)
			{
				TileEntityDigitalMiner tile = (TileEntityDigitalMiner) obj.getTileEntity(world);

				for (EntityPlayer player : tile.playersUsing)
				{
					Mekanism.packetHandler.sendTo(new TileEntityMessage(obj, tile.getFilterPacket(new ArrayList<>())), (EntityPlayerMP) player);
				}
			}
		}

		@SideOnly(Side.CLIENT)
		public static GuiScreen getGui(MinerGuiPacket packetType, int type, EntityPlayer player, World world, int x, int y, int z, int index)
		{
			if (type == 0)
				return new GuiDigitalMinerConfig(player, (TileEntityDigitalMiner) world.getTileEntity(x, y, z));
			if (type == 4)
				return new GuiDigitalMiner(player.inventory, (TileEntityDigitalMiner) world.getTileEntity(x, y, z));
			if (type == 5)
				return new GuiMFilterSelect(player, (TileEntityDigitalMiner) world.getTileEntity(x, y, z));
			if (packetType == MinerGuiPacket.CLIENT)
			{
				if (type == 1)
					return new GuiMItemStackFilter(player, (TileEntityDigitalMiner) world.getTileEntity(x, y, z));
				if (type == 2)
					return new GuiMOreDictFilter(player, (TileEntityDigitalMiner) world.getTileEntity(x, y, z));
				if (type == 3)
					return new GuiMMaterialFilter(player, (TileEntityDigitalMiner) world.getTileEntity(x, y, z));
				if (type == 6)
					return new GuiMModIDFilter(player, (TileEntityDigitalMiner) world.getTileEntity(x, y, z));
			}
			else if (packetType == MinerGuiPacket.CLIENT_INDEX)
			{
				if (type == 1)
					return new GuiMItemStackFilter(player, (TileEntityDigitalMiner) world.getTileEntity(x, y, z), index);
				if (type == 2)
					return new GuiMOreDictFilter(player, (TileEntityDigitalMiner) world.getTileEntity(x, y, z), index);
				if (type == 3)
					return new GuiMMaterialFilter(player, (TileEntityDigitalMiner) world.getTileEntity(x, y, z), index);
				if (type == 6)
					return new GuiMModIDFilter(player, (TileEntityDigitalMiner) world.getTileEntity(x, y, z), index);
			}

			return null;
		}

		@Override
		public void toBytes(ByteBuf dataStream)
		{
			dataStream.writeInt(this.packetType.ordinal());

			dataStream.writeInt(this.coord4D.xCoord);
			dataStream.writeInt(this.coord4D.yCoord);
			dataStream.writeInt(this.coord4D.zCoord);

			dataStream.writeInt(this.coord4D.dimensionId);

			dataStream.writeInt(this.guiType);

			if (this.packetType == MinerGuiPacket.CLIENT || this.packetType == MinerGuiPacket.CLIENT_INDEX)
				dataStream.writeInt(this.windowId);

			if (this.packetType == MinerGuiPacket.SERVER_INDEX || this.packetType == MinerGuiPacket.CLIENT_INDEX)
				dataStream.writeInt(this.index);
		}

		@Override
		public void fromBytes(ByteBuf dataStream)
		{
			this.packetType = MinerGuiPacket.values()[dataStream.readInt()];

			this.coord4D = new Coord4D(dataStream.readInt(), dataStream.readInt(), dataStream.readInt(), dataStream.readInt());

			this.guiType = dataStream.readInt();

			if (this.packetType == MinerGuiPacket.CLIENT || this.packetType == MinerGuiPacket.CLIENT_INDEX)
				this.windowId = dataStream.readInt();

			if (this.packetType == MinerGuiPacket.SERVER_INDEX || this.packetType == MinerGuiPacket.CLIENT_INDEX)
				this.index = dataStream.readInt();
		}
	}

	public enum MinerGuiPacket
	{
		SERVER,
		CLIENT,
		SERVER_INDEX,
		CLIENT_INDEX
	}
}
