package com.ironvellum.app.domain

import com.ironvellum.app.ui.components.setFigure
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class DistancesTest {
    @Test fun `mile conversion uses the exact international mile`() {
        assertEquals(1609.344, Distances.toMetres(1.0, LoadUnit.LB), 1e-9)
        assertEquals(1.609344, Distances.toKilometres(1.0, LoadUnit.LB), 1e-12)
        assertEquals(1.0, Distances.toUnit(1609.344, LoadUnit.LB), 1e-12)
    }

    @Test fun `kilometres and miles round-trip without changing storage`() {
        assertEquals(5.0, Distances.toKilometres(3.106855961, LoadUnit.LB), 1e-6)
        assertEquals(3.106855961, Distances.toUnit(Distances.toMetres(3.106855961, LoadUnit.LB), LoadUnit.LB), 1e-12)
    }

    @Test fun `five kilometres formats as 3 point 11 miles`() {
        assertEquals("5.0 km", Distances.withUnit(5000.0, LoadUnit.KG, 1, Locale.US))
        assertEquals("3.11 mi", "${Distances.trimmed(5000.0, LoadUnit.LB, 2, Locale.US)} ${Distances.label(LoadUnit.LB)}")
        assertEquals("3.107", Distances.fieldText(5.0, LoadUnit.LB))
        assertEquals("25 m", Distances.withUnit(25.0, LoadUnit.KG, locale = Locale.US))
        assertEquals("0.025 mi", Distances.withUnit(40.2336, LoadUnit.LB, locale = Locale.US))
    }
    @Test fun `zero decimal health totals keep metres and sub-mile precision coherent`() {
        assertEquals("750 m", Distances.withUnit(750.0, LoadUnit.KG, 0, Locale.US))
        assertEquals("0.466 mi", Distances.withUnit(750.0, LoadUnit.LB, 0, Locale.US))
    }
    @Test fun `session figures use the same unit as their short distance value`() {
        assertEquals("750 m · 2 min", setFigure(ExerciseMetric.DISTANCE_TIME, 0, 120, 750.0).figure)
        assertEquals("m · MIN", setFigure(ExerciseMetric.DISTANCE_TIME, 0, 120, 750.0).noun)
    }
}
