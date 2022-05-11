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
 *
 * A class that wraps the communication to Pioneer AVR devices by using Input/Ouptut streams.
 *
 * see {@link http ://www.pioneerelectronics.com/StaticFiles/PUSA/Files/Home%20Custom %20Install/VSX-1120-K-RS232.PDF}
 * for the protocol specs
 *
 * Based on the Onkyo binding by Pauli Anttila and others.
 *
 * @author Antoine Besnard - Initial contribution
 * @author Rainer Ostendorf - Initial contribution
 * @author Leroy Foerster - Listening Mode, Playing Listening Mode
 */
public abstract class StreamPanamaxFurmanConnection implements PanamaxFurmanConnection {
    private final Logger logger = LoggerFactory.getLogger(StreamPanamaxFurmanConnection.class);

    private final ProtocolMapper protocolMapper;

    private final List<PanamaxFurmanUpdateListener> updateListeners = new ArrayList<>();
    private final List<PanamaxFurmanDisconnectionListener> disconnectionListeners = new ArrayList<>();

    private InputStreamReaderThread inputStreamReaderThread;
    private BufferedWriter writer;

    public StreamPanamaxFurmanConnection() {
        this.protocolMapper = new TelnetAndRs232ProtocolMapper();
    }

    /**
     * Open the connection to the AVR.
     *
     * @throws IOException
     */
    protected abstract void openConnection() throws IOException;

    /**
     * Return the inputStream to read responses.
     *
     * @return
     * @throws IOException
     */
    protected abstract InputStream getInputStream() throws IOException;

    /**
     * Return the outputStream to send commands.
     *
     * @return
     * @throws IOException
     */
    protected abstract OutputStream getOutputStream() throws IOException;

    @Override
    public void addUpdateListener(PanamaxFurmanUpdateListener listener) {
        synchronized (updateListeners) {
            updateListeners.add(listener);
        }
    }

    @Override
    public void addDisconnectionListener(PanamaxFurmanDisconnectionListener listener) {
        synchronized (disconnectionListeners) {
            disconnectionListeners.add(listener);
        }
    }

    @Override
    public boolean connect() {
        if (!isConnected()) {
            try {
                openConnection();

                inputStreamReaderThread = new InputStreamReaderThread(getInputStream());
                // Start the inputStream reader thread
                inputStreamReaderThread.start();

                // Get Output stream
                writer = new BufferedWriter(new OutputStreamWriter(getOutputStream(), StandardCharsets.US_ASCII));
            } catch (IOException ioException) {
                logger.debug("Can't connect to {}. Cause: {}", getConnectionName(), ioException.getMessage());
            }
        }
        return isConnected();
    }

    @Override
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
     * Send a query to the Power Manager. It does not wait for a reply.
     **/
    @Override
    public boolean sendQuery(String channelString) {
        Integer outletNumber = AbstractPanamaxFurmanHandler.getOutletFromChannelUID(channelString);
        PowerManagerChannel channel = PowerManagerChannel.from(channelString);
        String testToTransmitToThing = protocolMapper.buildQueryString(channel, outletNumber);
        return sendRequestToDevice(testToTransmitToThing);
    }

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

    public boolean sendRequestToDevice(String textToSend) {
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
        PanamaxFurmanDisconnectionEvent event = new PanamaxFurmanDisconnectionEvent(StreamPanamaxFurmanConnection.this,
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
