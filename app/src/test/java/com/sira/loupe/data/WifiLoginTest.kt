package com.sira.loupe.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WifiLoginTest {

    @Test
    fun `a Samsung code is read`() {
        assertEquals(
            WifiLogin("Cafe 5G", "mountain-view"),
            WifiLogin.parse("WIFI:S:Cafe 5G;T:WPA;P:mountain-view;H:false;;"),
        )
    }

    @Test
    fun `order, case and a missing end don't matter`() {
        assertEquals(
            WifiLogin("Cafe", "mountain", isWpa3 = true, isHidden = true),
            WifiLogin.parse("wifi:T:sae;P:mountain;H:TRUE;S:Cafe"),
        )
    }

    @Test
    fun `marked characters belong to the name and password`() {
        assertEquals(
            WifiLogin("a;b:c", "p\\w;d,\"12"),
            WifiLogin.parse("""WIFI:S:a\;b\:c;T:WPA;P:p\\w\;d\,\"12;;"""),
        )
        assertEquals("pass:word", WifiLogin.parse("WIFI:S:a;T:WPA;P:pass:word;;")?.password)
    }

    @Test
    fun `open networks have no password`() {
        assertEquals(WifiLogin("Cafe", null), WifiLogin.parse("WIFI:S:Cafe;T:nopass;P:;;"))
        assertEquals(WifiLogin("Cafe", null), WifiLogin.parse("WIFI:S:Cafe;;"))
    }

    @Test
    fun `what Android can't join stays plain text`() {
        for (other in listOf(
            "", "https://example.com", "WIFI:", "WIFI:T:WPA;P:mountain;;", "WIFI:S:Cafe;T:WPA;P:short;;",
            "WIFI:S:Cafe;T:WEP;P:abcde;;", "WIFI:S:Cafe;T:WPA2-EAP;P:mountain;;",
            "WIFI:S:Cafe;T:WPA;P:पासवर्ड१२३;;", "WIFI:S:${"a".repeat(33)};;", "WIFI:S:Cafe;P:mountain;;",
        )) {
            assertNull(other, WifiLogin.parse(other))
        }
    }
}
