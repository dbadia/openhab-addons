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

import org.eclipse.jdt.annotation.NonNullByDefault;

/**
 * Represent a transport connection layer (telnet, RS232, http, etc) to a Panamax/Furman Power Conditioner
 *
 * @author Dave Badia - Initial contribution
 */
@NonNullByDefault
public interface PanamaxFurmanTransport {

    /**
     * @return the stream to receive updates from the Power Manager.
     */
    public InputStream getInputStream() throws IOException;

    /**
     * @return the stream to send commands to the Power Manager.
     */
    public OutputStream getOutputStream() throws IOException;
}
