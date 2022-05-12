/**
 * Copyright (c) 2010-2022 Contributors to the openHAB project
 *
 * See the NOTICE file(s) distributed with this work for additional
 * information.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0
 *
 * SPDX-License-Identifier: EPL-2.0
 */
package org.openhab.binding.panamaxfurman.internal.transport;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.binding.panamaxfurman.internal.PanamaxFurmanAbstractHandler;
import org.openhab.binding.panamaxfurman.internal.protocol.PowerManagerChannel;
import org.openhab.binding.panamaxfurman.internal.protocol.ProtocolMapper;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanConnectionBrokenEvent;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanConnectionEstablishedEvent;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanConnectivityListener;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanInformationReceivedEvent;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanInformationReceivedListener;
import org.openhab.binding.panamaxfurman.internal.util.Util;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.types.Command;
import org.openhab.core.types.State;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Wraps the communication to Panamax/Furman Power Manager devices using input/output streams that support asynchronous
 * updates from the Power Manager without polling (telnet, RS232, etc).
 *
 * see {@link http://resources.corebrands.com/products/M4315-PRO/pdf_M4315-PRO_manual.pdf}
 * for the protocol specs
 *
 * @author Dave Badia - Initial contribution
 */
@NonNullByDefault
public abstract class PanamaxFurmanHandlerToTransportStreamConnector
        implements PanamaxFurmanHandlerToTransportConnector {
    private final Logger logger = LoggerFactory.getLogger(PanamaxFurmanHandlerToTransportStreamConnector.class);

    private final Set<PanamaxFurmanInformationReceivedListener> informationReceivedListeners = Collections
            .synchronizedSet(new HashSet<>());
    private final Set<PanamaxFurmanConnectivityListener> connectivityListeners = Collections
            .synchronizedSet(new HashSet<>());

    protected final Object ioMutex = new Object();
    private final PanamaxFurmanTransport transport;
    private final ProtocolMapper protocolMapper;

    private volatile boolean stopReader = false;
    private @Nullable InputStreamReaderThread inputStreamReaderThread;
    private @Nullable BufferedWriter writer;

    public PanamaxFurmanHandlerToTransportStreamConnector(PanamaxFurmanTransport transport) {
        this.transport = transport;
        this.protocolMapper = new TelnetAndRs232ProtocolMapper();
    }

    /**
     * Open the connection to the Power Manager.
     */
    protected abstract void openConnection() throws IOException;

    /**
     * @return the stream to receive updates from the Power Manager.
     */
    protected abstract InputStream getInputStream() throws IOException;

    /**
     * @return the stream to send commands to the Power Manager.
     */
    protected abstract OutputStream getOutputStream() throws IOException;

    /**
     * {@inheritDoc}
     */
    @Override
    public void addConnectivityListener(PanamaxFurmanConnectivityListener listener) {
        connectivityListeners.add(listener);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void addInformationReceivedListener(PanamaxFurmanInformationReceivedListener listener) {
        informationReceivedListeners.add(listener);
    }

    public void connect() {
        synchronized (ioMutex) {
            if (!isConnected()) {
                try {
                    openConnection();

                    stopReader = false;
                    inputStreamReaderThread = new InputStreamReaderThread(getInputStream());
                    inputStreamReaderThread.start();

                    this.writer = new BufferedWriter(
                            new OutputStreamWriter(getOutputStream(), StandardCharsets.US_ASCII));
                } catch (IOException ioException) {
                    logger.debug("Can't connect to {}. Cause: {}", getConnectionName(), ioException.getMessage());
                    onIOError(ioException);
                }
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean sendQuery(String channelString) {
        Integer outletNumber = PanamaxFurmanAbstractHandler.getOutletFromChannelUID(channelString);
        PowerManagerChannel channel = PowerManagerChannel.from(channelString);
        String testToTransmitToThing = protocolMapper.buildQueryString(channel, outletNumber);
        return sendRequestToDevice(testToTransmitToThing);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean sendUpdateCommand(ChannelUID channelUID, Command command) {
        String channelString = channelUID.getId();
        Integer outletNumber = PanamaxFurmanAbstractHandler.getOutletFromChannelUID(channelString);
        PowerManagerChannel channel = PowerManagerChannel.from(channelString);
        if (!channel.getStateClass().isInstance(command)) {
            logger.error("Update command {} NOT sent:  it expected State of class {} but was passed {}", channel,
                    channel.getStateClass(), command.getClass());
            return true; // only return false on connection errors
        }
        State stateToSet = channel.getStateClass().cast(command);
        String testToTransmitToThing = protocolMapper.buildUpdateString(channel, outletNumber, stateToSet);
        return sendRequestToDevice(testToTransmitToThing);
    }

    @SuppressWarnings("null")
    public boolean sendRequestToDevice(@Nullable String textToSend) {
        if (textToSend == null) {
            return true;
        }
        boolean isSent = false;
        synchronized (ioMutex) {
            String command = textToSend;
            if (connect()) {
                try {
                    writer.write(command + "\r");
                    writer.flush();
                    isSent = true;
                    logger.debug("Chars sent to Power Manager @{}: {}", getConnectionName(), command);
                } catch (IOException e) {
                    onIOError(e);
                }
            }
        }
        return isSent;
    }

    /**
     * Must be invoked whenever a communication event takes place which indicates we have a connection with the Power
     * Conditioner device. Not to be invoked outside of this class
     */
    private void onConnected() {
        synchronized (ioMutex) {
            PanamaxFurmanConnectionEstablishedEvent connectedEvent = new PanamaxFurmanConnectionEstablishedEvent();
            connectivityListeners.stream().forEach(ul -> ul.onEvent(connectedEvent));
        }
    }

    private void onIOError(Exception e) {
        synchronized (ioMutex) {
            close();
            PanamaxFurmanConnectionBrokenEvent event = new PanamaxFurmanConnectionBrokenEvent(e.getMessage());
            connectivityListeners.stream().forEach(dl -> dl.onEvent(event));
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @SuppressWarnings("null")
    public void close() {
        synchronized (ioMutex) {
            stopReader = true;
            // This will close the socket which should unblock the call in InputStreamReaderThread.readLine()
            closeConnectionAndStreams();
            if (inputStreamReaderThread != null) {
                try {
                    inputStreamReaderThread.close();
                } finally {
                    inputStreamReaderThread = null;
                }
            }
        }
    }

    /**
     * Read incoming data from the BlueBOLT device and notify listeners for dataReceived and disconnection.
     *
     * @author Dave Badia
     *
     */
    private class InputStreamReaderThread extends Thread {
        private BufferedReader bufferedReader;

        /**
         * This latch is used to block the stop method until the reader is really stopped.
         */
        private CountDownLatch stopLatch;

        /**
         * Construct a reader thread that read the given inputStream
         */
        public InputStreamReaderThread(InputStream inputStream) {
            this.bufferedReader = new BufferedReader(new InputStreamReader(inputStream));
            this.stopLatch = new CountDownLatch(1);

            this.setDaemon(true);
            this.setName("PanamaxFurmanInputStreamReader-" + getConnectionName());
        }

        @Override
        public void run() {
            try {
                while (!stopReader && !Thread.currentThread().isInterrupted()) {
                    String receivedData = null;
                    try {
                        // Blocks forever until data is received so DO NOT synchronize
                        receivedData = bufferedReader.readLine();
                    } catch (SocketTimeoutException e) {
                        logger.debug("@{} SocketTimeoutException while trying to read data, retrying.  detail: {}",
                                getConnectionName(), e.getMessage());
                        // Let the while loop try again
                    }

                    if (receivedData != null) {
                        logger.debug("Data received from BlueBOLT @{}: {}", getConnectionName(), receivedData);
                        onConnected();
                        // Try to parse the event and if we can, notify our listeners
                        @Nullable
                        PanamaxFurmanInformationReceivedEvent infoEvent = protocolMapper
                                .parseUpdateIfSupported(receivedData);
                        if (infoEvent != null) {
                            synchronized (ioMutex) {
                                informationReceivedListeners.stream().forEach(ul -> ul.informationReceived(infoEvent));
                            }
                        }
                    }
                }
            } catch (IOException e) {
                logger.debug("Caught error during socket read: {}", e.getMessage());
                if (!stopReader) {
                    onIOError(e);
                }
            } finally {
                // Notify the stopReader method caller that the reader is stopped.
                this.stopLatch.countDown();
                Util.closeQuietly(bufferedReader);
            }
            logger.debug("InputStreamReaderThread thread exiting");
        }

        private void close() {
            try {
                // This needs to return quickly so keep the timeout short
                boolean stopped = this.stopLatch.await(500, TimeUnit.MILLISECONDS);
                if (!stopped) {
                    logger.debug("Timed out waiting for InputStreamReaderThread to stop");
                }
            } catch (InterruptedException e) {
                logger.debug("Timed out waiting for InputStreamReaderThread to stop");
            } finally {
                Util.closeQuietly(bufferedReader);
            }
        }
    }
}
