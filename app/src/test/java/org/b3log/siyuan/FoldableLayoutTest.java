package org.b3log.siyuan;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class FoldableLayoutTest {
    @Test
    public void changesScreensAfterBothSignalsAgree() {
        final FoldableLayout.ScreenTransition transition = new FoldableLayout.ScreenTransition();
        assertNull(transition.update(null, false, false));
        assertNull(transition.update(false, false, false));
        assertNull(transition.update(false, true, false));
        assertEquals("desktop", transition.update(true, true, false));
        assertNull(transition.update(true, true, false));
        assertNull(transition.update(false, true, false));
        assertEquals("mobile", transition.update(false, false, false));
    }

    @Test
    public void startsOnTheInnerScreenAndIgnoresSplitScreenChanges() {
        final FoldableLayout.ScreenTransition transition = new FoldableLayout.ScreenTransition();
        assertNull(transition.update(true, true, false));
        assertNull(transition.update(false, false, true));
        assertNull(transition.update(true, true, false));
        assertEquals("mobile", transition.update(false, false, false));
    }
}
