package com.limelight.utils;

import org.junit.Test;
import static org.junit.Assert.*;

public class LocalNetworkTest {
    @Test public void acceptsPrivateAndLinkLocalLiterals() {
        for (String ip : new String[]{"10.0.0.1", "172.16.0.1", "172.31.255.254",
                "192.168.10.20", "169.254.1.2", "fd00::2", "[fc01::1]", "fe80::1"}) {
            assertTrue(ip, LocalNetwork.isLocalLiteral(ip));
        }
    }

    @Test public void rejectsExternalNamesAndAmbiguousAddresses() {
        for (String ip : new String[]{null, "", "203.0.113.7", "172.15.1.2", "172.32.0.1",
                "127.0.0.1", "0.0.0.0", "192.168.1.256", "192.168.1.01", "192.168.1",
                "10.1", "0xA000001", "10.0.1.2.example", "pc.local", "pc", "pc:80",
                "[2001:db8::2]", "::ffff:203.0.113.7", "::1", "ff02::1", "fd00::1%abc"}) {
            assertFalse(String.valueOf(ip), LocalNetwork.isLocalLiteral(ip));
        }
    }
}
