package org.openhab.binding.panamaxfurman.internal.protocol;

import java.util.concurrent.TimeUnit;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.openhab.binding.panamaxfurman.internal.transport.PanamaxFurmanStreamTelnetTransport;
import org.slf4j.LoggerFactory;
import org.slf4j.impl.SimpleLogger;

@NonNullByDefault
public class ManualTest {

    @SuppressWarnings("null")
    public static void main(String[] args) {
        System.setProperty(SimpleLogger.DEFAULT_LOG_LEVEL_KEY, "DEBUG");
        System.setProperty(SimpleLogger.SHOW_SHORT_LOG_NAME_KEY, "true");
        System.setProperty(SimpleLogger.SHOW_DATE_TIME_KEY, "true");
        System.setProperty(SimpleLogger.DATE_TIME_FORMAT_KEY, "HH:mm:ss.SSS");
        LoggerFactory.getLogger("");

        PanamaxFurmanStreamTelnetTransport connection = new PanamaxFurmanStreamTelnetTransport("192.168.4.145", 23);
        try {
            connection.addInformationReceivedListener(event -> System.out.println("info: " + event));
            connection.addConnectivityListener(event -> System.out.println("connectivity: " + event));
            // connection.sendRequestToDevice("?OUTLETSTAT");
            connection.requestStatusOf("outlet1#power");
            connection.requestStatusOf("outlet4#power");
            connection.requestStatusOf("outlet3#power");
            Thread.sleep(TimeUnit.SECONDS.toMillis(5));
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            System.out.println("Done");
            connection.shutdown();
        }
    }
}
