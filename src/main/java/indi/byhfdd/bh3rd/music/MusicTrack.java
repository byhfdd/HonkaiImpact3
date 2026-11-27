package indi.byhfdd.bh3rd.music;

import indi.byhfdd.bh3rd.Main;
import net.minecraft.util.ResourceLocation;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Persistent IDs match the original disc registry names and the music pack's sound events. */
public enum MusicTrack {
    BCY("BCY", 4120),
    BEFALL("Befall", 3828),
    BHSJDGJ("BHSJDGJ", 3780),
    CYBERANGEL("Cyberangel", 3610),
    DACAPO("DaCapo", 2692),
    DUALEGO("DualEgo", 3763),
    GIRLINSIDE("GirlInside", 3796),
    IRAS17514("IRAS17514", 2698),
    MOONHALO("MoonHalo", 4082),
    NIGHTGLOW("Nightglow", 3670),
    OATHS("Oaths", 4807),
    QNZY("QNZY", 3957),
    QYX("QYX", 3519),
    REBURN("Reburn", 3613),
    REGRESSION("Regression", 4735),
    REORACLE("ReOracle", 4007),
    RUBIA("Rubia", 3892),
    STARFALL("Starfall", 3822),
    TRUE("TruE", 3750),
    WLZJ("WLZJ", 3274),
    XYNXSZR("XYNXSZR", 4030),
    LZ("LZ", 3537),
    ZCFZQ("ZCFZQ", 5761),
    NOCEILING("NoCeiling", 2607),
    MFXJDYY("MFXJDYY", 2160);

    private static final Map<String, MusicTrack> BY_ID = new HashMap<>();

    static {
        for (MusicTrack track : values()) BY_ID.put(track.id, track);
    }

    private final String id;
    private final int durationTicks;
    private final ResourceLocation sound;
    private final ResourceLocation cover;

    MusicTrack(String id, int durationTicks) {
        this.id = id;
        this.durationTicks = durationTicks;
        sound = new ResourceLocation(Main.MODID, "records." + id);
        cover = new ResourceLocation(Main.MODID, "textures/music/covers/" + id.toLowerCase(Locale.ROOT) + ".png");
    }

    public static MusicTrack byId(String id) { return BY_ID.get(id); }
    public String id() { return id; }
    int durationTicks() { return durationTicks; }
    public ResourceLocation sound() { return sound; }
    public ResourceLocation cover() { return cover; }
    public String titleKey() { return "record_player.track." + id + ".title"; }
    public String storyKey() { return "record_player.track." + id + ".story"; }
}
