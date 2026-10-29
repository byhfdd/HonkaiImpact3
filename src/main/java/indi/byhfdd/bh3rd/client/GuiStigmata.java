package indi.byhfdd.bh3rd.client;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.stigmata.ContainerStigmata;
import indi.byhfdd.bh3rd.stigmata.StigmataInventory;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public class GuiStigmata extends GuiContainer {

    private static final String LANG = "gui.bh3rd.stigmata.";
    private static final int TEXT = 0xE8F3FA;
    private static final int MUTED = 0xA3B6C9;
    private static final int ACCENT = 0xD5ABF2;

    private final ContainerStigmata stigmata;

    public GuiStigmata(ContainerStigmata container) {
        super(container);
        stigmata = container;
        xSize = 176;
        ySize = 184;
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        drawRect(guiLeft - 1, guiTop - 1, guiLeft + xSize + 1, guiTop + ySize + 1, 0xFF67597F);
        drawGradientRect(guiLeft, guiTop, guiLeft + xSize, guiTop + ySize, 0xFF2A2D49, 0xFF151F30);
        drawRect(guiLeft, guiTop, guiLeft + xSize, guiTop + 2, 0xFFC192E6);
        drawRect(guiLeft + 8, guiTop + 27, guiLeft + 168, guiTop + 28, 0xFF53496A);

        drawRect(guiLeft + 76, guiTop + 31, guiLeft + 100, guiTop + 55, 0xFF76588F);
        drawInventorySlot(ContainerStigmata.STIGMATA_X, ContainerStigmata.STIGMATA_Y);
        if (stigmata.getEquippedStack() == null) {
            drawRect(guiLeft + 87, guiTop + 39, guiLeft + 89, guiTop + 47, 0xFF735385);
            drawRect(guiLeft + 84, guiTop + 42, guiLeft + 92, guiTop + 44, 0xFF735385);
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                drawInventorySlot(
                    ContainerStigmata.INVENTORY_X + column * 18,
                    ContainerStigmata.INVENTORY_Y + row * 18);
            }
        }
        for (int column = 0; column < 9; column++) {
            drawInventorySlot(ContainerStigmata.INVENTORY_X + column * 18, ContainerStigmata.HOTBAR_Y);
        }
    }

    private void drawInventorySlot(int x, int y) {
        drawRect(guiLeft + x - 1, guiTop + y - 1, guiLeft + x + 17, guiTop + y + 17, 0xFF59667D);
        drawRect(guiLeft + x, guiTop + y, guiLeft + x + 16, guiTop + y + 16, 0xFF162334);
        drawRect(guiLeft + x, guiTop + y, guiLeft + x + 16, guiTop + y + 1, 0xFF0B1420);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        drawFittedText(I18n.format(LANG + "title"), 8, 8, 160, TEXT);
        drawCenteredFittedText(I18n.format(LANG + "slot"), 19, ACCENT);
        ItemStack equipped = stigmata.getEquippedStack();
        drawCenteredFittedText(equipped == null ? I18n.format(LANG + "empty") : equipped.getDisplayName(), 59, TEXT);
        drawCenteredFittedText(I18n.format(LANG + "level", StigmataInventory.REQUIRED_LEVEL), 71, MUTED);
        drawCenteredFittedText(I18n.format(LANG + "hint"), 82, MUTED);
        drawFittedText(I18n.format("container.inventory"), 8, 91, 160, MUTED);
    }

    private void drawCenteredFittedText(String text, int y, int color) {
        String fitted = fitText(text, 160);
        fontRendererObj.drawString(fitted, (xSize - fontRendererObj.getStringWidth(fitted)) / 2, y, color);
    }

    private void drawFittedText(String text, int x, int y, int maxWidth, int color) {
        fontRendererObj.drawString(fitText(text, maxWidth), x, y, color);
    }

    private String fitText(String text, int maxWidth) {
        if (fontRendererObj.getStringWidth(text) <= maxWidth) return text;
        return fontRendererObj.trimStringToWidth(text, maxWidth - fontRendererObj.getStringWidth("...")) + "...";
    }
}
