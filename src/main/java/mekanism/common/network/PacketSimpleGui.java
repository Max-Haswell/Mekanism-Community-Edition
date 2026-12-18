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
import mekanism.common.Mekanism;
import mekanism.common.PacketHandler;
import mekanism.common.base.IGuiProvider;
import mekanism.common.network.PacketSimpleGui.SimpleGuiMessage;
import mekanism.common.tile.TileEntityBasicBlock;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

public class PacketSimpleGui implements IMessageHandler<SimpleGuiMessage, IMessage>
{
	public static List<IGuiProvider> handlers = new ArrayList<IGuiProvider>();

	@Override
	public IMessage onMessage(SimpleGuiMessage message, MessageContext context)
	{
		EntityPlayer player = PacketHandler.getPlayer(context);

		if (!player.worldObj.isRemote)
		{
			/* TODO gamerforEA code replace, old code:
			World world = FMLCommonHandler.instance().getMinecraftServerInstance().worldServerForDimension(message.coord4D.dimensionId);
			if (world != null && message.coord4D.getTileEntity(world) instanceof TileEntityBasicBlock)
			{
				if (message.guiId == -1)
					return null;

				SimpleGuiMessage.openServerGui(message.guiHandler, message.guiId, (EntityPlayerMP) player, player.worldObj, message.coord4D);
			} */
			if (message.guiId == -1)
				return null;

			World world = player.worldObj;
			if (world.provider.dimensionId != message.coord4D.dimensionId)
				return null;

			if (EventConfig.paranoidNetwork)
			{
				TileEntity openedTile = ModUtils.getOpenedTile(player);
				if (!(openedTile instanceof TileEntityBasicBlock))
					return null;
				if (openedTile.xCoord != message.coord4D.xCoord || openedTile.yCoord != message.coord4D.yCoord || openedTile.zCoord != message.coord4D.zCoord)
					return null;
			}
			else
			{
				if (!message.coord4D.exists(world))
					return null;
				if (!(message.coord4D.getTileEntity(world) instanceof TileEntityBasicBlock))
					return null;
			}

			SimpleGuiMessage.openServerGui(message.guiHandler, message.guiId, (EntityPlayerMP) player, world, message.coord4D);
			// TODO gamerforEA code end
		}
		else
		{
			FMLCommonHandler.instance().showGuiScreen(SimpleGuiMessage.getGui(message.guiHandler, message.guiId, player, player.worldObj, message.coord4D));
			player.openContainer.windowId = message.windowId;
		}

		return null;
	}

	public static class SimpleGuiMessage implements IMessage
	{
		public Coord4D coord4D;

		public int guiHandler;

		public int guiId;

		public int windowId;

		public SimpleGuiMessage()
		{
		}

		public SimpleGuiMessage(Coord4D coord, int handler, int gui)
		{
			this.coord4D = coord;
			this.guiHandler = handler;
			this.guiId = gui;
		}

		public SimpleGuiMessage(Coord4D coord, int handler, int gui, int id)
		{
			this(coord, handler, gui);
			this.windowId = id;
		}

		public static void openServerGui(int handler, int id, EntityPlayerMP playerMP, World world, Coord4D obj)
		{
			playerMP.closeContainer();
			playerMP.getNextWindowId();

			int window = playerMP.currentWindowId;

			// TODO gamerforEA code clear:
			// Mekanism.packetHandler.sendTo(new SimpleGuiMessage(obj, handler, id, window), playerMP);

			Container newContainer = handlers.get(handler).getServerGui(id, playerMP, world, obj.xCoord, obj.yCoord, obj.zCoord);

			// TODO gamerforEA code start
			if (newContainer == null)
				return;

			Mekanism.packetHandler.sendTo(new SimpleGuiMessage(obj, handler, id, window), playerMP);
			// TODO gamerforEA code end

			playerMP.openContainer = newContainer;
			playerMP.openContainer.windowId = window;
			playerMP.openContainer.addCraftingToCrafters(playerMP);
		}

		@SideOnly(Side.CLIENT)
		public static GuiScreen getGui(int handler, int id, EntityPlayer player, World world, Coord4D obj)
		{
			return (GuiScreen) handlers.get(handler).getClientGui(id, player, world, obj.xCoord, obj.yCoord, obj.zCoord);
		}

		@Override
		public void toBytes(ByteBuf dataStream)
		{
			dataStream.writeInt(this.coord4D.xCoord);
			dataStream.writeInt(this.coord4D.yCoord);
			dataStream.writeInt(this.coord4D.zCoord);

			dataStream.writeInt(this.coord4D.dimensionId);

			dataStream.writeInt(this.guiHandler);
			dataStream.writeInt(this.guiId);
			dataStream.writeInt(this.windowId);
		}

		@Override
		public void fromBytes(ByteBuf dataStream)
		{
			this.coord4D = new Coord4D(dataStream.readInt(), dataStream.readInt(), dataStream.readInt(), dataStream.readInt());

			this.guiHandler = dataStream.readInt();
			this.guiId = dataStream.readInt();
			this.windowId = dataStream.readInt();
		}
	}
}
