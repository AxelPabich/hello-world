package de.pabich.buzzer.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeviceInfoTest {
    @Test
    fun `device info survives the codec, also with special characters in the model`() {
        for (info in listOf(
            Message.DeviceInfo("samsung SM-A556B", 384, 780, 1.0f),
            Message.DeviceInfo("OPPO CPH2305 | Test & = %", 360, 740, 1.3f),
        )) {
            assertEquals(info, MessageCodec.decode(MessageCodec.encode(info)))
        }
    }

    @Test
    fun `incomplete device info is ignored instead of crashing`() {
        assertNull(MessageCodec.decode("DEVICE|m=OPPO&w=360".toByteArray()))
    }
}
