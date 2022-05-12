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

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanConnectivityListener;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanInformationReceivedListener;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.types.Command;

/**
 * Represent a connection to a remote Power Manager
 *
 * @author Dave Badia - Initial contribution
 */
@NonNullByDefault
public interface PanamaxFurmanConnection {

    /**
     * Add an update listener.
     */
    public void addConnectivityListener(PanamaxFurmanConnectivityListener listener);

    /**
     * Add a disconnection listener
     */
    public void addInformationReceivedListener(PanamaxFurmanInformationReceivedListener listener);

    /**
     * Attempts to connect to the Power Manager if it is not connected
     *
     * @return true if the connection was successful or if it is already connected.
     */
    public boolean connect();

    /**
     * @return true if there is a currently an active connection to the Power Manager
     */
    public boolean isConnected();

    /**
     * Closes the connection and all associated resources
     */
    public void close();

    /**
     * Send a query to the Power Manager for the current state of an OH channel
     */
    public boolean sendQuery(String channelString);

    /**
     * Send a query to the Power Manager for the current state of an OH channel
     */
    public default boolean sendQuery(ChannelUID channelUID) {
        return sendQuery(channelUID.getId());
    }

    /**
     * Send an update command to the Power Manager based on the openHAB command
     */
    public boolean sendUpdateCommand(ChannelUID channelUID, Command command);

    /**
     * @return the name of this connection
     */
    public String getConnectionName();

    /**
     * Close the connection and all associated resources
     */
    public void closeConnectionAndStreams();
}
