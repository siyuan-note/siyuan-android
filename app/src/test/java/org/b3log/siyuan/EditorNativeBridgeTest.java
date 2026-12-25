package org.b3log.siyuan;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.regex.Pattern;

import org.junit.Test;

public final class EditorNativeBridgeTest {
    @Test
    public void rejectsCallsWithoutTheBridgeCapability() {
        final JSAndroid implementation = mock(JSAndroid.class);
        final EditorNativeBridge bridge = new EditorNativeBridge(implementation);
        final EditorNativeBridge otherBridge = new EditorNativeBridge(implementation);

        assertEquals("", bridge.invoke(null, "readClipboard", "[]"));
        assertEquals("", bridge.invoke(capability(otherBridge), "readClipboard", "[]"));
        verifyNoInteractions(implementation);
    }

    @Test
    public void preservesSynchronousResultsAndOnlyDispatchesDeclaredBridgeMethods() {
        final JSAndroid implementation = mock(JSAndroid.class);
        final EditorNativeBridge bridge = new EditorNativeBridge(implementation);
        final String capability = capability(bridge);
        when(implementation.readClipboard()).thenReturn("line one\nline two");

        assertEquals("[\"line one\\nline two\"]", bridge.invoke(capability, "readClipboard", "[]"));
        assertEquals("", bridge.invoke(capability, "onGalleryPermissionResult", "[true]"));
        assertEquals("", bridge.invoke(capability, "setWebViewFocusable", "[1]"));
        assertEquals("", bridge.invoke(capability, "setWebViewFocusable", "[true]"));
        verify(implementation).setWebViewFocusable(true);
    }

    @Test
    public void dispatchesReviewFullscreenOnlyWithBooleanArguments() {
        final JSAndroid implementation = mock(JSAndroid.class);
        final EditorNativeBridge bridge = new EditorNativeBridge(implementation);
        final String capability = capability(bridge);
        bridge.invoke(capability, "setReviewFullscreen", "[1]");
        verifyNoInteractions(implementation);
        when(implementation.supportsReviewFullscreen()).thenReturn(true);
        assertEquals("[true]", bridge.invoke(capability, "supportsReviewFullscreen", "[]"));
        bridge.invoke(capability, "setReviewFullscreen", "[true]");
        bridge.invoke(capability, "setReviewFullscreen", "[false]");
        verify(implementation).setReviewFullscreen(true);
        verify(implementation).setReviewFullscreen(false);
    }

    private static String capability(final EditorNativeBridge bridge) {
        final var matcher = Pattern.compile("const capability = \"([0-9a-f-]+)\";").matcher(bridge.bootstrap());
        assertTrue(matcher.find());
        return matcher.group(1);
    }
}
