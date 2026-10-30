package indi.byhfdd.bh3rd.moon.machine;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.util.StatCollector;

/** Native 1.7.10 container; all buttons are validated by ContainerMoonMachine on the server. */
@SideOnly(Side.CLIENT)
public class GuiMoonMachine extends GuiContainer {

    private final ContainerMoonMachine terminal;

    public GuiMoonMachine(ContainerMoonMachine container) {
        super(container);
        terminal = container;
        xSize = 248;
        ySize = 238;
    }

    @Override
    public void initGui() {
        super.initGui();
        buttonList.clear();
        for (int i = 0; i < 3; i++) buttonList.add(new GuiButton(i, guiLeft + 14, guiTop + 74 + 24 * i, 220, 20, ""));
        refreshButtons();
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        refreshButtons();
    }

    private void refreshButtons() {
        if (buttonList.size() < 3) return;
        int[] s = terminal.status;
        String[] labels = { "", "", "" };
        switch (s[0]) {
            case 0:
                labels[0] = "升级基地（月尘 " + 24 * s[1] + "）";
                labels[1] = "返回进入月球前的位置";
                break;
            case 1:
                labels[0] = "交付残片8 → 月尘12 / 媒介2";
                labels[1] = "交付遗存4 → 月尘20 / 电路1";
                labels[2] = "交付月尘32 → 残片6";
                break;
            case 2:
                if (s[7] > 0) labels[0] = s[6] > 0 ? "解析序列运行中…" : "领取魂钢素体 ×" + s[7];
                else {
                    labels[0] = "残片Θ ×8 → 素体 ×1";
                    labels[1] = "媒介Ω ×4 → 素体 ×2";
                    labels[2] = "变体Ξ ×1 → 素体 ×4";
                }
                break;
            case 3:
                labels[0] = "升级工坊（残片" + 4 * (s[3] + 1) + " / 月尘" + 8 * (s[3] + 1) + "）";
                labels[1] = "部署 / 找回马克兔（月尘 ×4）";
                break;
            case 4:
                labels[0] = "素体 ×4 → 钻石 ×2";
                labels[1] = "素体 ×2 → 末影珍珠 ×2";
                labels[2] = "素体8 / 变体2 → 下界之星1";
                break;
            case 5:
                labels[0] = s[4] == 0 ? "修复回收坞（月尘 ×16）" : "回收残片（月尘 ×2）";
                if (s[4] != 0) {
                    labels[1] = "回收媒介（月尘 ×2）";
                    labels[2] = "传送至新亚特拉庇护所";
                }
                break;
            case 6:
                labels[0] = s[4] == 0 ? "修复锚点（月尘 ×8）" : "传送至新亚特拉庇护所";
                break;
            case 7:
                labels[0] = s[8] == 2 ? "领取三轮挑战奖励" : s[8] == 1 ? "灾异挑战进行中…" : "启动三轮挑战（月尘 ×8）";
                if (s[8] == 1) labels[1] = "放弃本轮挑战（保留冷却）";
                break;
            default:
                break;
        }
        for (int i = 0; i < 3; i++) {
            GuiButton button = (GuiButton) buttonList.get(i);
            button.displayString = labels[i];
            button.visible = !labels[i].isEmpty();
            button.enabled = true;
            if (s[0] == 0 && i == 0) button.enabled = s[1] < 5 && s[2] >= MoonBaseData.upgradeLoad(s[1]);
            if (s[0] == 1) button.enabled = s[11] > 0;
            if (s[0] == 2 && s[7] > 0) button.enabled = s[6] == 0;
            if (s[0] == 3 && i == 0) button.enabled = s[3] < 4 && s[3] + 1 < s[1];
            if (s[0] == 5 && s[4] != 0 && i < 2) button.enabled = s[5] > 0;
            if (s[0] == 7 && i == 0) button.enabled = s[8] != 1 && (s[8] == 2 || s[12] == 0);
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.enabled && button.id >= 0 && button.id <= 2) {
            mc.playerController.sendEnchantPacket(inventorySlots.windowId, button.id);
        }
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        drawRect(guiLeft, guiTop, guiLeft + xSize, guiTop + ySize, 0xFF0A1420);
        drawRect(guiLeft + 2, guiTop + 2, guiLeft + xSize - 2, guiTop + ySize - 2, 0xFF172733);
        drawRect(guiLeft + 2, guiTop + 2, guiLeft + xSize - 2, guiTop + 4, 0xFF64E6AE);
        drawRect(guiLeft + 10, guiTop + 24, guiLeft + xSize - 10, guiTop + 70, 0xFF0B1924);
        for (int i = 0; i < inventorySlots.inventorySlots.size(); i++) {
            net.minecraft.inventory.Slot slot = inventorySlots.inventorySlots.get(i);
            int x = guiLeft + slot.xDisplayPosition;
            int y = guiTop + slot.yDisplayPosition;
            drawRect(x - 1, y - 1, x + 17, y + 17, 0xFF567078);
            drawRect(x, y, x + 16, y + 16, 0xFF0A1420);
        }
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        int[] s = terminal.status;
        int type = Math.max(0, Math.min(7, s[0]));
        String name = StatCollector.translateToLocal("tile.moonMachine." + BlockMoonMachine.NAMES[type] + ".name");
        fontRendererObj.drawString(name, 14, 11, 0x9AF3CE);
        fontRendererObj.drawString("新亚特拉基地 Lv." + s[1] + "   工坊 Lv." + s[3], 16, 30, 0xD7E4EF);
        String load = s[1] >= 5 ? s[2] + " / MAX" : s[2] + " / " + MoonBaseData.upgradeLoad(s[1]);
        fontRendererObj.drawString("负载功率（基地经验） " + load, 16, 44, 0xA6BACB);
        String info = "设备直接使用背包材料，留意材料与空间。";
        if (type == 1) info = "本游戏日剩余委托：" + s[11] + "/3";
        if (type == 2) info = s[7] == 0 ? "选择解析序列，完成后由提交者领取。" : "魂钢素体 ×" + s[7] + "   剩余 " + s[6] + " 秒";
        if (type == 3) info = "马克兔跟随、近距探矿、脉冲支援；工坊强化。";
        if (type == 5) info = "采区剩余回收额度：" + s[5] + "/16（每次冷却5秒）";
        if (type == 6) info = "主控二级后可修复，连接庇护所。";
        if (type == 7) info = s[8] == 0 ? "冷却 " + s[12] + " 秒；离开64格会放弃挑战。"
            : "第 " + s[9] + "/3 波   剩余目标：" + s[10] + (s[8] == 2 ? "   可领奖" : "");
        fontRendererObj.drawString(info, 16, 60, 0x65D8C5);
        fontRendererObj.drawString("背包", 43, 148, 0xA6BACB);
    }
}
