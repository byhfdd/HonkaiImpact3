package indi.byhfdd.bh3rd.music.client;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.music.ContainerRecordPlayer;
import indi.byhfdd.bh3rd.music.MusicTrack;
import indi.byhfdd.bh3rd.music.TileRecordPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;

import static indi.byhfdd.bh3rd.music.client.RecordPlayerLayout.BODY_TOP;
import static indi.byhfdd.bh3rd.music.client.RecordPlayerLayout.BUTTON_GAP;
import static indi.byhfdd.bh3rd.music.client.RecordPlayerLayout.BUTTON_HEIGHT;
import static indi.byhfdd.bh3rd.music.client.RecordPlayerLayout.COVER_TOP;
import static indi.byhfdd.bh3rd.music.client.RecordPlayerLayout.FIRST_ROW;
import static indi.byhfdd.bh3rd.music.client.RecordPlayerLayout.ROW_BOTTOM_GAP;
import static indi.byhfdd.bh3rd.music.client.RecordPlayerLayout.ROW_HEIGHT;

@SideOnly(Side.CLIENT)
public final class GuiRecordPlayer extends GuiContainer {

    private static final int TEXT = 0xFFF3EBDA;
    private static final int MUTED = 0xFF9EB1C8;
    private static final int ACCENT = 0xFF6CE9EF;
    private static final int EDGE = 0xFF395270;
    private static final int PANEL = 0xFF101A2B;
    private static final int PLAY = 0;
    private static final int STOP = 1;
    private static final int CLOSE = 2;

    private final TileRecordPlayer tile;
    private RecordPlayerLayout layout;
    private MusicTrack selection;
    private ResourceLocation cover;
    private List<String> story = Collections.emptyList();
    private int trackScroll;
    private int storyScroll;
    private GuiButton playButton;
    private GuiButton stopButton;

    public GuiRecordPlayer(ContainerRecordPlayer container) {
        super(container);
        tile = container.tile();
    }

    @Override
    public void initGui() {
        layout = new RecordPlayerLayout(width, height, fontRendererObj.FONT_HEIGHT);
        xSize = layout.width;
        ySize = layout.height;
        super.initGui();
        int buttonX = guiLeft + layout.contentLeft;
        int buttonY = guiTop + layout.buttonTop;
        int buttonWidth = layout.buttonWidth();
        playButton = new PlayerButton(PLAY, buttonX, buttonY, buttonWidth, BUTTON_HEIGHT, text("play"));
        stopButton = new PlayerButton(STOP, buttonX + buttonWidth + BUTTON_GAP, buttonY, buttonWidth, BUTTON_HEIGHT,
            text("stop"));
        buttonList.add(playButton);
        buttonList.add(stopButton);
        buttonList.add(new PlayerButton(CLOSE, guiLeft + xSize - 24, guiTop + 6, 17, 16, "×"));
        int previousStoryScroll = storyScroll;
        select(selection);
        storyScroll = clampScroll(previousStoryScroll, story.size(), layout.storyLines);
        trackScroll = clampScroll(trackScroll, tile.tracks().size(), layout.visibleRows);
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        List<MusicTrack> tracks = tile.tracks();
        if (selection == null && !tracks.isEmpty()) select(tracks.get(0));
        else if (selection != null && !tracks.contains(selection)) select(null);
        trackScroll = clampScroll(trackScroll, tracks.size(), layout.visibleRows);
        playButton.enabled = selection != null && selection != tile.playing() && ClientRecordPlayback.hasSound(selection);
        stopButton.enabled = tile.playing() != null;

        panel(0, 0, xSize, ySize, 0xFF4A6482, 0xFF111A2A);
        panel(5, 5, xSize - 5, 25, EDGE, 0xFF1F2D45);
        label(text("title"), 13, 12, TEXT);
        rect(98, 9, 130, 11, ACCENT);
        rect(134, 9, 141, 11, EDGE);
        panel(6, BODY_TOP, layout.sidebarRight, layout.bodyBottom, EDGE, PANEL);
        panel(layout.detailsLeft, BODY_TOP, layout.detailsRight, layout.bodyBottom, EDGE, PANEL);
        panel(6, ySize - 17, xSize - 6, ySize - 6, EDGE, 0xFF17253A);
        center(text("hint"), xSize / 2, ySize - 16, MUTED);
        label(I18n.format("gui.bh3rd.record_player.count", tracks.size()), 13, 36, MUTED);
        drawTracks(tracks, mouseX - guiLeft, mouseY - guiTop);
        drawDetails();
    }

    private void drawTracks(List<MusicTrack> tracks, int mouseX, int mouseY) {
        if (tracks.isEmpty()) label(text("empty"), 13, 54, MUTED);
        int rowRight = layout.rowRight();
        for (int i = trackScroll; i < Math.min(trackScroll + layout.visibleRows, tracks.size()); i++) {
            MusicTrack track = tracks.get(i);
            int y = FIRST_ROW + (i - trackScroll) * ROW_HEIGHT;
            boolean chosen = track == selection;
            int rowBottom = y + ROW_HEIGHT - ROW_BOTTOM_GAP;
            boolean hovered = inside(mouseX, mouseY, 11, y, rowRight, rowBottom);
            panel(11, y, rowRight, rowBottom, chosen ? ACCENT : EDGE,
                chosen ? 0xFF163743 : hovered ? 0xFF24384C : 0xFF1B293D);
            discIcon(16, y + 4, track == tile.playing() ? ACCENT : 0xFF879DEC);
            fitted(I18n.format(track.titleKey()), 30, y + 5, rowRight - 34, TEXT);
        }
        if (tracks.size() > layout.visibleRows) {
            scrollbar(layout.sidebarRight - 4, FIRST_ROW, layout.visibleRows * ROW_HEIGHT - ROW_BOTTOM_GAP,
                trackScroll, tracks.size() - layout.visibleRows);
        }
    }

    private void drawDetails() {
        int coverLeft = layout.contentLeft;
        int coverSide = layout.coverSide;
        panel(coverLeft, COVER_TOP, coverLeft + coverSide, COVER_TOP + coverSide, EDGE, 0xFF15243B);
        if (cover != null) {
            GL11.glColor4f(1, 1, 1, 1);
            mc.getTextureManager().bindTexture(cover);
            int imageSide = coverSide - 4;
            func_146110_a(guiLeft + coverLeft + 2, guiTop + COVER_TOP + 2, 0, 0,
                imageSide, imageSide, imageSide, imageSide);
        } else {
            int centerX = coverLeft + coverSide / 2;
            int centerY = COVER_TOP + coverSide / 2;
            String caption = text("no_cover");
            boolean showCaption = fontRendererObj.getStringWidth(caption) <= coverSide - 8;
            discIcon(centerX - 5, centerY - (showCaption ? 9 : 4), 0xFF446B87);
            if (showCaption) center(caption, centerX, centerY + 5, MUTED);
        }
        int titleX = layout.titleLeft();
        int titleY = COVER_TOP + Math.max(5, (coverSide - 27) / 2);
        int titleWidth = layout.contentRight - titleX;
        if (selection != null) {
            fitted(I18n.format(selection.titleKey()), titleX, titleY, titleWidth, TEXT);
            boolean available = ClientRecordPlayback.hasSound(selection);
            boolean playing = selection == tile.playing();
            String key = !available ? "missing_pack" : playing ? "playing" : "ready";
            fitted(text(key), titleX, titleY + 15, titleWidth, !available ? 0xFFFFD181 : playing ? ACCENT : MUTED);
        } else {
            fitted(text("select"), titleX, titleY, titleWidth, MUTED);
        }

        int storyX = layout.contentLeft + 6;
        panel(layout.contentLeft, layout.storyTop, layout.contentRight, layout.storyBottom, EDGE, 0xFF152237);
        label(text("story"), storyX, layout.storyTop + 5, ACCENT);
        for (int line = storyScroll; line < Math.min(storyScroll + layout.storyLines, story.size()); line++) {
            label(story.get(line), storyX, layout.storyTextTop + (line - storyScroll) * layout.lineHeight, TEXT);
        }
        if (layout.storyLines > 0 && story.size() > layout.storyLines) {
            scrollbar(layout.contentRight - 5, layout.storyTextTop, layout.storyLines * layout.lineHeight,
                storyScroll, story.size() - layout.storyLines);
        }
    }

    private void select(MusicTrack track) {
        selection = track;
        cover = null;
        story = Collections.emptyList();
        storyScroll = 0;
        if (track == null) return;
        story = fontRendererObj.listFormattedStringToWidth(I18n.format(track.storyKey()), layout.storyTextWidth);
        try (InputStream image = mc.getResourceManager().getResource(track.cover()).getInputStream()) {
            cover = track.cover();
        } catch (IOException ignored) {
            // Cover art is optional, including for packs distributed later.
        }
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int direction = Integer.signum(Mouse.getEventDWheel());
        if (direction == 0) return;
        int x = Mouse.getEventX() * width / mc.displayWidth - guiLeft;
        int y = height - Mouse.getEventY() * height / mc.displayHeight - 1 - guiTop;
        if (inside(x, y, 6, BODY_TOP, layout.sidebarRight, layout.bodyBottom)) {
            trackScroll = clampScroll(trackScroll - direction, tile.tracks().size(), layout.visibleRows);
        } else if (inside(x, y, layout.contentLeft, layout.storyTop, layout.contentRight, layout.storyBottom)) {
            storyScroll = clampScroll(storyScroll - direction, story.size(), layout.storyLines);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        int x = mouseX - guiLeft;
        int y = mouseY - guiTop;
        if (mouseButton != 0 || !inside(x, y, 11, FIRST_ROW, layout.rowRight(),
            FIRST_ROW + layout.visibleRows * ROW_HEIGHT)) return;
        int row = y - FIRST_ROW;
        int index = trackScroll + row / ROW_HEIGHT;
        List<MusicTrack> tracks = tile.tracks();
        if (row % ROW_HEIGHT < ROW_HEIGHT - ROW_BOTTOM_GAP && index < tracks.size()) select(tracks.get(index));
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == CLOSE) {
            mc.thePlayer.closeScreen();
        } else if (button.id == STOP) {
            mc.playerController.sendEnchantPacket(inventorySlots.windowId, ContainerRecordPlayer.STOP);
        } else if (button.id == PLAY) {
            int index = tile.tracks().indexOf(selection);
            if (index >= 0) mc.playerController.sendEnchantPacket(inventorySlots.windowId, index);
        }
    }

    private void scrollbar(int x, int y, int height, int offset, int maxOffset) {
        rect(x, y, x + 2, y + height, EDGE);
        int marker = y + (height - 7) * offset / maxOffset;
        rect(x, marker, x + 2, marker + 7, ACCENT);
    }

    private void discIcon(int x, int y, int centerColor) {
        rect(x + 1, y, x + 10, y + 9, 0xFF0A0E18);
        rect(x, y + 2, x + 11, y + 7, 0xFF0A0E18);
        rect(x + 3, y + 2, x + 8, y + 7, centerColor);
        rect(x + 5, y + 4, x + 6, y + 5, 0xFF112030);
    }

    private void panel(int x1, int y1, int x2, int y2, int edge, int fill) {
        rect(x1, y1, x2, y2, edge);
        rect(x1 + 1, y1 + 1, x2 - 1, y2 - 1, fill);
    }

    private void rect(int x1, int y1, int x2, int y2, int color) {
        drawRect(guiLeft + x1, guiTop + y1, guiLeft + x2, guiTop + y2, color);
    }

    private void label(String label, int x, int y, int color) {
        fontRendererObj.drawString(label, guiLeft + x, guiTop + y, color);
    }

    private void fitted(String label, int x, int y, int width, int color) {
        if (fontRendererObj.getStringWidth(label) > width) label = fontRendererObj.trimStringToWidth(label, width - 6) + "…";
        label(label, x, y, color);
    }

    private void center(String label, int x, int y, int color) {
        label(label, x - fontRendererObj.getStringWidth(label) / 2, y, color);
    }

    private static String text(String key) { return I18n.format("gui.bh3rd.record_player." + key); }

    private static int clampScroll(int offset, int size, int visible) {
        return Math.max(0, Math.min(offset, size - visible));
    }

    private static boolean inside(int x, int y, int left, int top, int right, int bottom) {
        return x >= left && y >= top && x < right && y < bottom;
    }

    private static final class PlayerButton extends GuiButton {

        private PlayerButton(int id, int x, int y, int width, int height, String text) {
            super(id, x, y, width, height, text);
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY) {
            if (!visible) return;
            boolean hovered = enabled && inside(mouseX, mouseY, xPosition, yPosition, xPosition + width, yPosition + height);
            drawRect(xPosition, yPosition, xPosition + width, yPosition + height, enabled ? ACCENT : EDGE);
            drawRect(xPosition + 1, yPosition + 1, xPosition + width - 1, yPosition + height - 1,
                hovered ? 0xFF28536A : 0xFF203249);
            int color = enabled ? TEXT : MUTED;
            int x = xPosition + width / 2;
            int y = yPosition + (height - 8) / 2;
            if (id == PLAY || id == STOP) {
                int left = x - (mc.fontRenderer.getStringWidth(displayString) + 12) / 2;
                if (id == PLAY) {
                    for (int i = 0; i < 4; i++) drawRect(left + i, y + i, left + i + 1, y + 8 - i, color);
                } else {
                    drawRect(left, y + 1, left + 6, y + 7, color);
                }
                mc.fontRenderer.drawStringWithShadow(displayString, left + 12, y, color);
            } else {
                drawCenteredString(mc.fontRenderer, displayString, x, y, color);
            }
        }
    }
}
