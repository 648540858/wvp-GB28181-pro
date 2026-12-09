package com.genersoft.iot.vmp.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IpPortUtilTest {

    @Test
    void concatenateIpv4AndPort() {
        assertEquals("192.168.11.104:5060", IpPortUtil.concatenateIpAndPort("192.168.11.104", "5060"));
    }

    @Test
    void concatenateBracketedIpv4AndPort() {
        // 大华设备会在 Request-URI 中给 IPv4 额外添加方括号
        assertEquals("192.168.11.104:5060", IpPortUtil.concatenateIpAndPort("[192.168.11.104]", "5060"));
    }

    @Test
    void concatenateIpv6AndPort() {
        assertEquals("[2001:db8::1]:5060", IpPortUtil.concatenateIpAndPort("2001:db8::1", "5060"));
    }

    @Test
    void concatenateBracketedIpv6AndPort() {
        assertEquals("[2001:db8::1]:5060", IpPortUtil.concatenateIpAndPort("[2001:db8::1]", "5060"));
    }

    @Test
    void rejectInvalidPort() {
        assertThrows(IllegalArgumentException.class, () -> IpPortUtil.concatenateIpAndPort("192.168.11.104", "abc"));
        assertThrows(IllegalArgumentException.class, () -> IpPortUtil.concatenateIpAndPort("192.168.11.104", "70000"));
        assertThrows(IllegalArgumentException.class, () -> IpPortUtil.concatenateIpAndPort("192.168.11.104", ""));
    }

    @Test
    void rejectInvalidIp() {
        assertThrows(IllegalArgumentException.class, () -> IpPortUtil.concatenateIpAndPort(null, "5060"));
        assertThrows(IllegalArgumentException.class, () -> IpPortUtil.concatenateIpAndPort("  ", "5060"));
        assertThrows(IllegalArgumentException.class, () -> IpPortUtil.concatenateIpAndPort("invalid.ip", "5060"));
    }
}
