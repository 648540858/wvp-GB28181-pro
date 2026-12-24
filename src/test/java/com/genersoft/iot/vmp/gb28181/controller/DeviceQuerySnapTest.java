package com.genersoft.iot.vmp.gb28181.controller;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeviceQuerySnapTest {

    private final DeviceQuery deviceQuery = new DeviceQuery();

    @Test
    void resolveSnapFileShouldRejectTraversal() {
        assertNull(deviceQuery.resolveSnapFile("..", "channel", null));
        assertNull(deviceQuery.resolveSnapFile("../../etc", "channel", null));
        assertNull(deviceQuery.resolveSnapFile("device", "..\\channel", null));
        assertNull(deviceQuery.resolveSnapFile("device", "channel", "../secret"));
    }

    @Test
    void resolveSnapFileShouldKeepNormalSnapshotInsideSnapDir() {
        Path path = deviceQuery.resolveSnapFile("34020000001320000001", "34020000001320000002", null);

        assertNotNull(path);
        assertTrue(path.endsWith("snap/34020000001320000001_34020000001320000002.jpg"));
    }
}
