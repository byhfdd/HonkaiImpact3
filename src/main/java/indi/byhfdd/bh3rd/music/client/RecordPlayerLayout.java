package indi.byhfdd.bh3rd.music.client;

/** All coordinates are in Minecraft's scaled GUI pixels, relative to the window origin. */
final class RecordPlayerLayout {

    static final int BODY_TOP = 29;
    static final int FIRST_ROW = 49;
    static final int ROW_HEIGHT = 19;
    static final int ROW_BOTTOM_GAP = 2;
    static final int COVER_TOP = 35;
    static final int BUTTON_HEIGHT = 19;
    static final int BUTTON_GAP = 8;
    private static final int COVER_STORY_GAP = 6;
    private static final int STORY_TEXT_INSET = 17;
    private static final int STORY_BOTTOM_PADDING = 5;

    final int width;
    final int height;
    final int bodyBottom;
    final int sidebarRight;
    final int visibleRows;
    final int detailsLeft;
    final int detailsRight;
    final int contentLeft;
    final int contentRight;
    final int coverSide;
    final int buttonTop;
    final int storyTop;
    final int storyBottom;
    final int storyTextTop;
    final int storyTextWidth;
    final int storyLines;
    final int lineHeight;

    RecordPlayerLayout(int screenWidth, int screenHeight, int fontHeight) {
        width = Math.min(448, screenWidth - 16);
        height = Math.min(288, screenHeight - 12);
        bodyBottom = height - 22;
        sidebarRight = Math.min(140, width / 3 + 6);
        visibleRows = (bodyBottom - FIRST_ROW - 5) / ROW_HEIGHT;

        detailsLeft = sidebarRight + 6;
        detailsRight = width - 6;
        contentLeft = detailsLeft + 7;
        contentRight = detailsRight - 7;
        buttonTop = bodyBottom - BUTTON_HEIGHT - 7;
        storyBottom = buttonTop - 6;
        lineHeight = fontHeight + 1;
        int contentHeight = storyBottom - COVER_TOP;
        int preferredStoryLines = height >= 250 ? 5 : 4;
        int coverHeightLimit = contentHeight - COVER_STORY_GAP - STORY_TEXT_INSET
            - STORY_BOTTOM_PADDING - preferredStoryLines * lineHeight;
        int coverWidthLimit = (contentRight - contentLeft) * 5 / 12;
        int targetCoverSide = Math.min(112, contentHeight * 5 / 9);
        coverSide = Math.max(24, Math.min(targetCoverSide, Math.min(coverWidthLimit, coverHeightLimit)));
        storyTop = COVER_TOP + coverSide + COVER_STORY_GAP;
        storyTextTop = storyTop + STORY_TEXT_INSET;
        storyTextWidth = contentRight - contentLeft - 16;
        storyLines = Math.max(0, (storyBottom - storyTextTop - STORY_BOTTOM_PADDING) / lineHeight);
    }

    int rowRight() { return sidebarRight - 7; }
    int titleLeft() { return contentLeft + coverSide + 9; }
    int buttonWidth() { return (contentRight - contentLeft - BUTTON_GAP) / 2; }
}
