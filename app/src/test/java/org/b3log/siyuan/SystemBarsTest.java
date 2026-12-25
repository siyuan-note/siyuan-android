package org.b3log.siyuan;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class SystemBarsTest {
    @Test
    public void reviewOnlyReservesTheExposedPartOfRoundedCorners() {
        assertEquals(0, SystemBars.cornerInset(0, 0));
        assertEquals(50, SystemBars.cornerInset(50, 0));
        assertEquals(10, SystemBars.cornerInset(50, 20));
        assertEquals(0, SystemBars.cornerInset(50, 50));
        assertEquals(0, SystemBars.cornerInset(50, 60));
    }
}
