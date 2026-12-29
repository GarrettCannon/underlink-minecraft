package io.underlink.tunnel

import computer.iroh.SecretKey
import java.net.IDN
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AddressTest {
    @Test fun anAddressReadsBackAsItsId() {
        repeat(50) {
            val id = SecretKey.fromBytes(Host.newSecretKey()).public()
            val address = addressOf(id)
            assertEquals(id, parseAddress(address))
            assertEquals(id, parseAddress(address.uppercase()))
            // Minecraft passes the host through this, and blanks it if it throws.
            assertEquals(address, IDN.toASCII(address))
        }
    }

    @Test fun otherHostNamesAreLeftToDns() {
        assertNull(parseAddress("example.com"))
        assertNull(parseAddress("tooshort.iroh"))
        assertNull(parseAddress("1".repeat(52) + ".iroh"))
    }
}
