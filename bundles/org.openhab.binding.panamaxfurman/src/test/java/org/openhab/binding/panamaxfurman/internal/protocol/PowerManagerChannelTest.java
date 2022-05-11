package org.openhab.binding.panamaxfurman.internal.protocol;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.openhab.binding.panamaxfurman.internal.protocol.PowerManagerChannel;

public class PowerManagerChannelTest {
    /**
     * BRAND("powerManagerInfo#brandInfo", StringType.class, false, true),
     * MODEL("powerManagerInfo#modelInfo", StringType.class, false, true),
     * FIRMWARE("powerManagerInfo#firmwareVersionInfo", StringType.class, false, true),
     * POWER("power", OnOffType.class, true, false),;
     *
     */
    @ParameterizedTest
    @CsvSource({ "BRAND, powerManagerInfo#brandInfo", "MODEL, powerManagerInfo#modelInfo", "POWER, outlet3#power" })
    public void testParse(String expected, String channelString) throws Throwable {
        PowerManagerChannel result = PowerManagerChannel.from(channelString);
        assertEquals(expected, result.toString());
    }
}
