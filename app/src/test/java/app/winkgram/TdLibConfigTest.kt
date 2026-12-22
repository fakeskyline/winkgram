package app.winkgram

import app.winkgram.data.tdlib.TdLibConfig
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TdLibConfigTest {
    @Test fun rejectsMissingCredentials() {
        assertFalse(TdLibConfig(0, "").isConfigured)
        assertFalse(TdLibConfig(123, "").isConfigured)
    }

    @Test fun acceptsConfiguredCredentials() {
        assertTrue(TdLibConfig(12345, "hash").isConfigured)
    }
}
