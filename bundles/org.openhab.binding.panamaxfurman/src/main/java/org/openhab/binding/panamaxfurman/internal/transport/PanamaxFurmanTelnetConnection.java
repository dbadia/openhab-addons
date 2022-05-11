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

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.binding.panamaxfurman.internal.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Wraps the communication to a BlueBOLT device via telnet
 *
 * @author Dave Badia - Initial contribution
 */
@NonNullByDefault
public class PanamaxFurmanTelnetConnection extends PanamaxFurmanStreamConnection {
    private static final int TIMEOUT_MILLIS = 1000;

    private final Logger logger = LoggerFactory.getLogger(PanamaxFurmanTelnetConnection.class);

    private final String address;
    private final int port;

    private @Nullable Socket telnetSocket;
    private @Nullable InputStream in;
    private @Nullable OutputStream out;

    public PanamaxFurmanTelnetConnection(String address, int port) {
        this.address = address;
        this.port = port;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected synchronized void openConnection() throws IOException {
        logger.debug("Connecting to {}:{}", address, port);

        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(address, port), TIMEOUT_MILLIS * 2);
        socket.setKeepAlive(true);
        socket.setSoTimeout(TIMEOUT_MILLIS);

        try {
            this.in = socket.getInputStream();
            this.out = socket.getOutputStream();
        } catch (IOException e) {
            Util.closeQuietly(socket);
        }

        this.telnetSocket = socket;
        logger.debug("Connected to {}", getConnectionName());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public synchronized boolean isConnected() {
        return this.telnetSocket != null && this.in != null && this.out != null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public synchronized void close() {
        super.close();
        Util.closeQuietly(in);
        in = null;
        Util.closeQuietly(out);
        out = null;
        Util.closeQuietly(telnetSocket);
        telnetSocket = null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected synchronized InputStream getInputStream() throws IOException {
        InputStream is = this.in; // Local variable required to avoid @Nullable mismatch error
        if (is == null) {
            throw new IllegalStateException("getInputStream() called but we are not connected");
        }
        return is;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected synchronized OutputStream getOutputStream() throws IOException {
        OutputStream os = this.out; // Local variable required to avoid @Nullable mismatch error
        if (os == null) {
            throw new IllegalStateException("getOutputStream() called but we are not connected");
        }
        return os;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getConnectionName() {
        return address;
    }
}
