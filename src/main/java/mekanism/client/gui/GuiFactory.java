package mekanism.client.gui;

import cpw.mods.fml.client.FMLClientHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import mekanism.api.Coord4D;
import mekanism.api.util.ListUtils;
import mekanism.client.gui.element.*;
import mekanism.client.render.MekanismRenderer;
import mekanism.client.sound.SoundHandler;
import mekanism.common.Mekanism;
import mekanism.common.Tier;
import mekanism.common.base.IFactory;
import mekanism.common.inventory.container.ContainerFactory;
import mekanism.common.item.ItemGaugeDropper;
import mekanism.common.network.PacketTileEntity;
import mekanism.common.tile.TileEntityFactory;
import mekanism.common.util.LangUtils;
import mekanism.common.util.MekanismUtils;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

@SideOnly(Side.CLIENT)
public class GuiFactory extends GuiMekanism
{
	public TileEntityFactory tileEntity;

	public GuiFactory(InventoryPlayer inventory, TileEntityFactory tentity)
	{
		super(tentity, new ContainerFactory(inventory, tentity));
		this.tileEntity = tentity;
		this.ySize += 11;
		this.guiElements.add(new GuiRedstoneControl(this, this.tileEntity, this.tileEntity.tier.guiLocation));
		this.guiElements.add(new GuiSecurityTab(this, this.tileEntity, this.tileEntity.tier.guiLocation));
		this.guiElements.add(new GuiUpgradeTab(this, this.tileEntity, this.tileEntity.tier.guiLocation));
		this.guiElements.add(new GuiRecipeType(this, this.tileEntity, this.tileEntity.tier.guiLocation));
		this.guiElements.add(new GuiSideConfigurationTab(this, this.tileEntity, this.tileEntity.tier.guiLocation));
		this.guiElements.add(new GuiTransporterConfigTab(this, 34, this.tileEntity, this.tileEntity.tier.guiLocation));
		this.guiElements.add(new GuiSortingTab(this, this.tileEntity, this.tileEntity.tier.guiLocation));
		this.guiElements.add(new GuiEnergyInfo(new GuiElement.IInfoHandler()
		{
			@Override
			public List<String> getInfo()
			{
				String multiplier = MekanismUtils.getEnergyDisplay(GuiFactory.this.tileEntity.lastUsage);
				return ListUtils.asList(LangUtils.localize("gui.using") + ": " + multiplier + "/t", LangUtils.localize("gui.needed") + ": " + MekanismUtils.getEnergyDisplay(GuiFactory.this.tileEntity.getMaxEnergy() - GuiFactory.this.tileEntity.getEnergy()));
			}
		}, this, this.tileEntity.tier.guiLocation));
	}

	@Override
	protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY)
	{
		int xAxis = mouseX - (this.width - this.xSize) / 2;
		int yAxis = mouseY - (this.height - this.ySize) / 2;
		this.fontRendererObj.drawString(this.tileEntity.getInventoryName(), this.xSize / 2 - this.fontRendererObj.getStringWidth(this.tileEntity.getInventoryName()) / 2, 4, 4210752);
		this.fontRendererObj.drawString(LangUtils.localize("container.inventory"), 8, this.ySize - 93 + 2, 4210752);
		if (xAxis >= 165 && xAxis <= 169 && yAxis >= 17 && yAxis <= 69)
			this.drawCreativeTabHoveringText(MekanismUtils.getEnergyDisplay(this.tileEntity.getEnergy()), xAxis, yAxis);

		if (xAxis >= 8 && xAxis <= 168 && yAxis >= 78 && yAxis <= 83)
			if (this.tileEntity.recipeType.usesFuel())
				this.drawCreativeTabHoveringText(this.tileEntity.gasTank.getGas() != null ? this.tileEntity.gasTank.getGas().getGas().getLocalizedName() + ": " + this.tileEntity.gasTank.getStored() : LangUtils.localize("gui.none"), xAxis, yAxis);
			else if (this.tileEntity.recipeType == IFactory.RecipeType.INFUSING)
				this.drawCreativeTabHoveringText(this.tileEntity.infuseStored.type != null ? this.tileEntity.infuseStored.type.getLocalizedName() + ": " + this.tileEntity.infuseStored.amount : LangUtils.localize("gui.empty"), xAxis, yAxis);

		super.drawGuiContainerForegroundLayer(mouseX, mouseY);
	}

	@Override
	protected void drawGuiContainerBackgroundLayer(float partialTick, int mouseX, int mouseY)
	{
		this.mc.renderEngine.bindTexture(this.tileEntity.tier.guiLocation);
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		int guiWidth = (this.width - this.xSize) / 2;
		int guiHeight = (this.height - this.ySize) / 2;
		this.drawTexturedModalRect(guiWidth, guiHeight, 0, 0, this.xSize, this.ySize);
		int var10000 = mouseX - guiWidth;
		var10000 = mouseY - guiHeight;
		int displayInt = this.tileEntity.getScaledEnergyLevel(52);
		this.drawTexturedModalRect(guiWidth + 165, guiHeight + 17 + 52 - displayInt, 176, 52 - displayInt, 4, displayInt);
		int xOffset = this.tileEntity.tier == Tier.FactoryTier.BASIC ? 59 : this.tileEntity.tier == Tier.FactoryTier.ADVANCED ? 39 : 33;
		int xDistance = this.tileEntity.tier == Tier.FactoryTier.BASIC ? 38 : this.tileEntity.tier == Tier.FactoryTier.ADVANCED ? 26 : 19;

		for (int i = 0; i < this.tileEntity.tier.processes; ++i)
		{
			int xPos = xOffset + i * xDistance;
			displayInt = this.tileEntity.getScaledProgress(20, i);
			this.drawTexturedModalRect(guiWidth + xPos, guiHeight + 33, 176, 52, 8, displayInt);
		}

		if (this.tileEntity.recipeType.usesFuel())
		{
			if (this.tileEntity.getScaledGasLevel(160) > 0)
				this.displayGauge(8, 78, this.tileEntity.getScaledGasLevel(160), 5, this.tileEntity.gasTank.getGas().getGas().getIcon());
		}
		else if (this.tileEntity.recipeType == IFactory.RecipeType.INFUSING && this.tileEntity.getScaledInfuseLevel(160) > 0)
			this.displayGauge(8, 78, this.tileEntity.getScaledInfuseLevel(160), 5, this.tileEntity.infuseStored.type.icon);

		super.drawGuiContainerBackgroundLayer(partialTick, mouseX, mouseY);
	}

	public void displayGauge(int xPos, int yPos, int sizeX, int sizeY, IIcon icon)
	{
		if (icon != null)
		{
			int guiWidth = (this.width - this.xSize) / 2;
			int guiHeight = (this.height - this.ySize) / 2;
			this.mc.renderEngine.bindTexture(MekanismRenderer.getBlocksTexture());
			this.drawTexturedModelRectFromIcon(guiWidth + xPos, guiHeight + yPos, icon, sizeX, sizeY);
		}
	}

	@Override
	protected void mouseClicked(int x, int y, int button)
	{
		super.mouseClicked(x, y, button);
		if (button == 0 || Keyboard.isKeyDown(42))
		{
			int xAxis = x - (this.width - this.xSize) / 2;
			int yAxis = y - (this.height - this.ySize) / 2;
			if (xAxis > 8 && xAxis < 168 && yAxis > 78 && yAxis < 83)
			{
				ItemStack stack = this.mc.thePlayer.inventory.getItemStack();
				if (stack != null && stack.getItem() instanceof ItemGaugeDropper)
				{
					ArrayList data = new ArrayList();
					data.add(1);
					Mekanism.packetHandler.sendToServer(new PacketTileEntity.TileEntityMessage(Coord4D.get(this.tileEntity), data));
					SoundHandler.playSound("gui.button.press");
				}
			}
		}

	}

	// TODO gamerforEA code start
	@Override
	protected void handleMouseClick(Slot slot, int slotIdx, int ctrlDown, int key)
	{
		if (!isShiftKeyDown())
			super.handleMouseClick(slot, slotIdx, ctrlDown, key);
	}

	@Override
	public void handleMouseInput()
	{
		if (!isShiftKeyDown())
			super.handleMouseInput();
	}

	@Override
	protected void keyTyped(char key, int keyCode)
	{
		GameSettings settings = FMLClientHandler.instance().getClient().gameSettings;
		if (keyCode != settings.keyBindDrop.getKeyCode() && !isShiftKeyDown())
			super.keyTyped(key, keyCode);
	}

	@Override
	protected boolean checkHotbarKeys(int keyCode)
	{
		return false;
	}
	// TODO gamerforEA code end
}
