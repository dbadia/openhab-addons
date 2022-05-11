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
public class TelnetPanamaxFurmanConnection extends StreamPanamaxFurmanConnection {
    private static final int TIMEOUT_MILLIS = 1000;

    private final Logger logger = LoggerFactory.getLogger(TelnetPanamaxFurmanConnection.class);

    private final String address;
    private final int port;

    private @Nullable Socket telnetSocket;
    private @Nullable InputStream in;
    private @Nullable OutputStream out;

    public TelnetPanamaxFurmanConnection(String address, int port) {
        this.address = address;
        this.port = port;
    }

    @Override
    protected void openConnection() throws IOException {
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

    @Override
    public boolean isConnected() {
        return this.telnetSocket != null;
    }

    @Override
    public void close() {
        super.close();
        Util.closeQuietly(in);
        in = null;
        Util.closeQuietly(out);
        out = null;
        Util.closeQuietly(telnetSocket);
        telnetSocket = null;
    }

    @Override
    public String getConnectionName() {
        return address;
    }

    @Override
    protected @Nullable InputStream getInputStream() throws IOException {
        return this.in;
    }

    @Override
    protected @Nullable OutputStream getOutputStream() throws IOException {
        return this.out;
    }
}
