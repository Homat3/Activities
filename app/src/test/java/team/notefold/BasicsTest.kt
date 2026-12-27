package team.notefold
import org.junit.Test
import org.junit.Assert.*
import team.notefold.domain.*

class BasicsTest {
    @Test fun calendarDay() {
        assertNull(dateOrNull("2026-02-29"))
        assertNotNull(dateOrNull("2028-02-29"))
        assertNull(clockOrNull("24:00"))
    }
}
