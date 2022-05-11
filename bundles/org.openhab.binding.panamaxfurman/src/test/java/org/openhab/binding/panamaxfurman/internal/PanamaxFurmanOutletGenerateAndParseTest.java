package org.openhab.binding.panamaxfurman.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

public class PanamaxFurmanOutletGenerateAndParseTest {

    @ParameterizedTest
    @CsvSource(value = { "1,outlet1#power", "null, blah" }, nullValues = { "null" })
    public void testParse(Integer expected, String channelUID) throws Throwable {
        Integer result = AbstractPanamaxFurmanHandler.getOutletFromChannelUID(channelUID);
        assertEquals(expected, result);
    }
}
