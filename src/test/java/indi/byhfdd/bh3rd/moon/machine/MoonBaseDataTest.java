package indi.byhfdd.bh3rd.moon.machine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

public class MoonBaseDataTest {

    @Test
    public void harvestingTheSameGeographicAreaCannotBeResetByReplacingADevice() {
        MoonBaseData data = new MoonBaseData();
        for (int i = 0; i < MoonBaseData.SALVAGE_LIMIT; i++) assertTrue(data.takeSalvage(171, 2, 2));
        assertEquals(0, data.salvageRemaining(171, 63, 63));
        assertFalse(data.takeSalvage(171, 5, 5));
        assertEquals(16, data.salvageRemaining(171, 64, 0));
        assertEquals(16, data.salvageRemaining(172, 2, 2));
        assertEquals(16, data.salvageRemaining(171, -1, -1));
    }

    @Test
    public void progressSalvageAndPersonalLimitsSurviveSaving() {
        MoonBaseData data = new MoonBaseData();
        data.addLoad(40);
        data.upgrade();
        data.upgradeWorkshop();
        data.finishCommission("player", 10);
        data.reserveChallenge("player", 12500L);
        data.takeSalvage(171, 0, 0);
        NBTTagCompound saved = new NBTTagCompound();
        data.writeToNBT(saved);
        MoonBaseData restored = new MoonBaseData();
        restored.readFromNBT(saved);
        assertEquals(2, restored.getLevel());
        assertEquals(1, restored.getWorkshopLevel());
        assertEquals(40, restored.getLoad());
        assertEquals(15, restored.salvageRemaining(171, 8, 8));
        assertEquals(2, restored.commissionsRemaining("player", 10));
        assertEquals(3, restored.commissionsRemaining("player", 11));
        assertEquals(3, restored.commissionsRemaining("other", 10));
        assertEquals(12500L, restored.challengeReadyAt("player"));
    }

    @Test
    public void loadIsExperienceAndWorkshopIsBoundedByBaseLevel() {
        MoonBaseData data = new MoonBaseData();
        data.addLoad(39);
        assertFalse(data.canUpgrade());
        assertFalse(data.canUpgradeWorkshop());
        data.addLoad(1);
        assertTrue(data.canUpgrade());
        data.upgrade();
        data.upgradeWorkshop();
        assertFalse(data.canUpgradeWorkshop());
        data.addLoad(Integer.MAX_VALUE);
        for (int i = 0; i < 10; i++) {
            data.upgrade();
            data.upgradeWorkshop();
        }
        assertEquals(5, data.getLevel());
        assertEquals(4, data.getWorkshopLevel());
        assertFalse(data.canUpgrade());
    }

    @Test
    public void terminalReceivesFullLoadThroughSignedWindowProperties() {
        for (int load : new int[] { 30001, 32768, 65535, 65536, 1000000 }) {
            short low = (short) load;
            short high = (short) (load >>> 16);
            assertEquals(load, ContainerMoonMachine.combineLoad(low, high));
        }
    }

    @Test
    public void recallingAnUnloadedRobotInvalidatesTheOldPersistedCopy() {
        MoonBaseData data = new MoonBaseData();
        data.bindRobot("owner", "old-drone");
        data.bindRobot("owner", "new-drone");
        NBTTagCompound saved = new NBTTagCompound();
        data.writeToNBT(saved);
        MoonBaseData restored = new MoonBaseData();
        restored.readFromNBT(saved);
        assertFalse(restored.isCurrentRobot("owner", "old-drone"));
        assertTrue(restored.isCurrentRobot("owner", "new-drone"));
        assertFalse(restored.isCurrentRobot("other-owner", "new-drone"));
    }
}
