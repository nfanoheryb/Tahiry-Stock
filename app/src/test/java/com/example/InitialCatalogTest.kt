package com.example

import com.example.data.InitialCatalog
import com.example.model.PartCategory
import com.example.model.classifyPartCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InitialCatalogTest {

    @Test
    fun `parses full spare parts csv catalog accurately`() {
        val parts = InitialCatalog.defaultPartsFromSeed()
        assertEquals(235, parts.size)

        val deraerAv = parts.first { it.name == "DERAER AV" }
        assertEquals("14", deraerAv.refCode)
        assertEquals(-4L, deraerAv.quantity)
        assertEquals(3800L, deraerAv.purchasePrice)
        assertEquals(4000L, deraerAv.sellingPrice)

        val fitra = parts.first { it.name == "FITRA" }
        assertEquals("1,521,771,078", fitra.refCode)
        assertEquals(9L, fitra.quantity)
        assertEquals(1000L, fitra.purchasePrice)
        assertEquals(1300L, fitra.sellingPrice)

        val ataxAly = parts.first { it.name == "ATAX ALY" }
        assertEquals(0L, ataxAly.quantity)
        assertEquals(7200L, ataxAly.purchasePrice)
        assertEquals(8000L, ataxAly.sellingPrice)

        val poanieLafo = parts.first { it.name == "POANIE LAFO" }
        assertEquals("10", poanieLafo.refCode)
        assertEquals(0L, poanieLafo.quantity)
        assertEquals(0L, poanieLafo.purchasePrice)
        assertEquals(0L, poanieLafo.sellingPrice)
    }

    @Test
    fun `classifies representative parts into expected categories`() {
        assertEquals(PartCategory.TIRES_TUBES, classifyPartCategory("PNEUS VTT CABALO"))
        assertEquals(PartCategory.CHAINS_GEARS, classifyPartCategory("DERAER 7 SPID"))
        assertEquals(PartCategory.ENGINE_IGNITION, classifyPartCategory("BOGIE 4T"))
        assertEquals(PartCategory.LIGHTS_ELECTRICAL, classifyPartCategory("AMPOL CLINOTA LAID"))
        assertEquals(PartCategory.BRAKES_CABLES, classifyPartCategory("TANAPIEN LF"))
        assertTrue(PartCategory.entries.isNotEmpty())
    }
}
