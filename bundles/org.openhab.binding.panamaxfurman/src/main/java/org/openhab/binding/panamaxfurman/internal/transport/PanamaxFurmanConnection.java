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

import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanDisconnectionListener;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanUpdateListener;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.types.Command;

/**
 * Represent a connection to a remote Pioneer AVR.
 *
 * @author Antoine Besnard - Initial contribution
 * @author Leroy Foerster - Listening Mode, Playing Listening Mode
 */
public interface PanamaxFurmanConnection {

    /**
     * Add an update listener. It is notified when an update is received from the AVR.
     */
    public void addUpdateListener(PanamaxFurmanUpdateListener listener);

    /**
     * Add a disconnection listener. It is notified when the AVR is disconnected.
     */
    public void addDisconnectionListener(PanamaxFurmanDisconnectionListener listener);

    /**
     * Connect to the receiver. Return true if the connection has succeeded or if already connected.
     */
    public boolean connect();

    /**
     * Return true if this manager is connected to the AVR.
     */
    public boolean isConnected();

    /**
     * Closes the connection.
     */
    public void close();

    /**
     * Send a query to the Power Manager
     */
    public boolean sendQuery(String channelString);

    public default boolean sendQuery(ChannelUID channelUID) {
        return sendQuery(channelUID.getId());
    }

    /**
     * Send a power command to the BlueBOLT device based on the openHAB command
     */
    public boolean sendUpdateCommand(ChannelUID channelUID, Command command);

    /**
     * Return the connection name
     */
    public String getConnectionName();

}
