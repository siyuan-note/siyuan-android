package org.b3log.siyuan;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class TabletDisplayInsetsTest {
    @Test
    public void cornerClearanceAccountsForNativeInsets() {
        assertEquals(48, TabletDisplayInsets.cornerInset(48, 48, 48));
        assertEquals(30, TabletDisplayInsets.cornerInset(48, 30, 48));
        assertEquals(7, TabletDisplayInsets.cornerInset(48, 48, 24));
        assertEquals(0, TabletDisplayInsets.cornerInset(48, 40, 24));
        assertEquals(0, TabletDisplayInsets.cornerInset(48, 48, 0));
    }
}
