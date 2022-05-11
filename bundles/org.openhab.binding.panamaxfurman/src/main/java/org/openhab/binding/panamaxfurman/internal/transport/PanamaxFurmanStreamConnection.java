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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.binding.panamaxfurman.internal.AbstractPanamaxFurmanHandler;
import org.openhab.binding.panamaxfurman.internal.protocol.PowerManagerChannel;
import org.openhab.binding.panamaxfurman.internal.protocol.ProtocolMapper;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanDisconnectionEvent;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanDisconnectionListener;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanStatusUpdateEvent;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanUpdateListener;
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
public abstract class PanamaxFurmanStreamConnection implements PanamaxFurmanConnection {
    private final Logger logger = LoggerFactory.getLogger(PanamaxFurmanStreamConnection.class);

    private final List<PanamaxFurmanUpdateListener> updateListeners = new ArrayList<>();
    private final List<PanamaxFurmanDisconnectionListener> disconnectionListeners = new ArrayList<>();

    private final ProtocolMapper protocolMapper;

    private @Nullable InputStreamReaderThread inputStreamReaderThread;
    private @Nullable BufferedWriter writer;

    public PanamaxFurmanStreamConnection() {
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
    public void addUpdateListener(PanamaxFurmanUpdateListener listener) {
        synchronized (updateListeners) {
            updateListeners.add(listener);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void addDisconnectionListener(PanamaxFurmanDisconnectionListener listener) {
        synchronized (disconnectionListeners) {
            disconnectionListeners.add(listener);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean connect() {
        if (!isConnected()) {
            try {
                openConnection();

                inputStreamReaderThread = new InputStreamReaderThread(getInputStream());
                inputStreamReaderThread.start();

                this.writer = new BufferedWriter(new OutputStreamWriter(getOutputStream(), StandardCharsets.US_ASCII));
            } catch (IOException ioException) {
                logger.debug("Can't connect to {}. Cause: {}", getConnectionName(), ioException.getMessage());
            }
        }
        return isConnected();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @SuppressWarnings("null")
    public void close() {
        if (inputStreamReaderThread != null) {
            try {
                inputStreamReaderThread.stopReader();
            } finally {
                inputStreamReaderThread = null;
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean sendQuery(String channelString) {
        Integer outletNumber = AbstractPanamaxFurmanHandler.getOutletFromChannelUID(channelString);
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
        Integer outletNumber = AbstractPanamaxFurmanHandler.getOutletFromChannelUID(channelString);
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
        String command = textToSend;
        boolean isSent = false;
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

        return isSent;
    }

    private void onIOError(Exception e) {
        logger.warn("BlueBOLT @{} is disconnected.", getConnectionName(), e);
        close();
        PanamaxFurmanDisconnectionEvent event = new PanamaxFurmanDisconnectionEvent(PanamaxFurmanStreamConnection.this,
                e);
        for (PanamaxFurmanDisconnectionListener disconnectionListener : disconnectionListeners) {
            disconnectionListener.onDisconnection(event);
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
        private volatile boolean stopReader;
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
                        receivedData = bufferedReader.readLine();
                    } catch (SocketTimeoutException e) {
                        // Do nothing. Just happen to allow the thread to check if it has to stop.
                    }

                    if (receivedData != null) {
                        logger.debug("Data received from BlueBOLT @{}: {}", getConnectionName(), receivedData);
                        PanamaxFurmanStatusUpdateEvent event = protocolMapper.parseUpdate(receivedData);
                        if (event != null) {
                            synchronized (updateListeners) {
                                for (PanamaxFurmanUpdateListener updateListener : updateListeners) {
                                    updateListener.statusUpdateReceived(event);
                                }
                            }
                        }
                    }
                }
            } catch (IOException e) {
                onIOError(e);
            }

            // Notify the stopReader method caller that the reader is stopped.
            this.stopLatch.countDown();
        }

        /**
         * Stop this reader. Block until the reader is really stopped.
         */
        public void stopReader() {
            this.stopReader = true;
            try {
                this.stopLatch.await(1, TimeUnit.SECONDS);
                logger.debug("Stream reader thread stopped");
            } catch (InterruptedException e) {
                // The timeout is just here for safety and to be sure that the call to this method will not
                // block the caller indefinitely.
                logger.warn("Timed out waiting for stopLatch on reader");
            }
            Util.closeQuietly(writer);
        }
    }
}
