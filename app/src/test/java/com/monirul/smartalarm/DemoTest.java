package com.monirul.smartalarm;
import static org.junit.Assert.*;
import org.junit.Test;
public class DemoTest {
    @Test public void lastsOneDayOnly() {
        long t = 1_800_000_000_000L;
        assertFalse(Store.demoLive(0, t));
        assertTrue(Store.demoLive(t, t));
        assertTrue(Store.demoLive(t, t + Store.DEMO - 1));
        assertFalse(Store.demoLive(t, t + Store.DEMO));
        assertFalse("clock moved back", Store.demoLive(t, t - 1));
    }
}
