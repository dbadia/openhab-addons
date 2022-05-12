package org.openhab.binding.panamaxfurman.internal.protocol;

import java.util.concurrent.TimeUnit;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.openhab.binding.panamaxfurman.internal.transport.PanamaxFurmanStreamTelnetTransport;
import org.slf4j.LoggerFactory;

@NonNullByDefault
public class ManualTest {

    @SuppressWarnings("null")
    public static void main(String[] args) {
        System.setProperty(org.slf4j.impl.SimpleLogger.DEFAULT_LOG_LEVEL_KEY, "DEBUG");
        LoggerFactory.getLogger("");

        PanamaxFurmanStreamTelnetTransport connection = new PanamaxFurmanStreamTelnetTransport("192.168.4.145", 23);
        try {
            boolean connected = connection.connect();
            connection.addInformationReceivedListener(event -> System.out.println("received " + event));
            System.out.println("connected=" + connected);
            if (connected) {
                // connection.sendRequestToDevice("?OUTLETSTAT");
                connection.sendRequestToDevice("?ID");
                Thread.sleep(TimeUnit.SECONDS.toMillis(5));
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            System.out.println("Done");
            connection.close();
        }
    }
}
