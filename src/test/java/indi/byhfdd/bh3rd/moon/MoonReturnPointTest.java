package indi.byhfdd.bh3rd.moon;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

public class MoonReturnPointTest {

    @Test
    public void returnAddressSurvivesSaveWithoutLosingDimensionOrFractionalPosition() {
        MoonReturnPoint result = MoonReturnPoint.read(MoonReturnPoint.capture(-1, -128.75D, 72.25D, 31.5D, 123.0F).write());
        assertNotNull(result);
        assertEquals(-1, result.dimension);
        assertEquals(-128.75D, result.x, 0.0D);
        assertEquals(72.25D, result.y, 0.0D);
        assertEquals(31.5D, result.z, 0.0D);
        assertEquals(123.0F, result.yaw, 0.0F);
    }

    @Test
    public void missingPartialOrNonFiniteAddressRequiresSafeFallback() {
        assertNull(MoonReturnPoint.read(new NBTTagCompound()));
        NBTTagCompound partial = new NBTTagCompound();
        partial.setBoolean("valid", true);
        assertNull(MoonReturnPoint.read(partial));
        assertNull(MoonReturnPoint.read(MoonReturnPoint.capture(0, Double.NaN, 80, 0, 0).write()));
        assertNull(MoonReturnPoint.read(MoonReturnPoint.capture(0, 0, 0, 0, 0).write()));
        assertNull(MoonReturnPoint.read(MoonReturnPoint.capture(0, 30000000, 80, 0, 0).write()));
    }
}
