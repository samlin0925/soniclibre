// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VendorAutostartTest {

    @Test
    fun xiaomiBrands_shareTheSecurityCenterScreen() {
        val expected = VendorAutostart.candidatesFor("Xiaomi")
        assertEquals("com.miui.securitycenter", expected.single().packageName)
        assertEquals(expected, VendorAutostart.candidatesFor("Redmi"))
        assertEquals(expected, VendorAutostart.candidatesFor("POCO"))
    }

    @Test
    fun matchingIgnoresCaseAndSpaces() {
        assertEquals(VendorAutostart.candidatesFor("huawei"), VendorAutostart.candidatesFor(" HUAWEI "))
    }

    @Test
    fun relatedBrandsMapToTheSameVendor() {
        assertEquals(VendorAutostart.candidatesFor("oppo"), VendorAutostart.candidatesFor("realme"))
        assertEquals(VendorAutostart.candidatesFor("vivo"), VendorAutostart.candidatesFor("iQOO"))
        assertEquals(VendorAutostart.candidatesFor("huawei"), VendorAutostart.candidatesFor("HONOR"))
    }

    @Test
    fun unknownOrStockVendors_haveNoCandidates() {
        assertTrue(VendorAutostart.candidatesFor("Google").isEmpty())
        assertTrue(VendorAutostart.candidatesFor("").isEmpty())
        assertTrue(VendorAutostart.candidatesFor("unknown").isEmpty())
    }

    @Test
    fun everyCandidateHasFullyQualifiedNames() {
        listOf("xiaomi", "huawei", "oppo", "vivo", "samsung", "asus").forEach { vendor ->
            val candidates = VendorAutostart.candidatesFor(vendor)
            assertTrue(vendor, candidates.isNotEmpty())
            candidates.forEach {
                assertTrue(it.className, it.className.startsWith(it.packageName.substringBefore('.')))
            }
        }
    }
}
