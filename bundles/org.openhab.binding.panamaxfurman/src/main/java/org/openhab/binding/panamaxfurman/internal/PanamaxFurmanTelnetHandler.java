/**
 * Copyright (c) 2022-2022 Contributors to the openHAB project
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
package org.openhab.binding.panamaxfurman.internal;

import org.openhab.binding.panamaxfurman.internal.transport.PanamaxFurmanConnection;
import org.openhab.binding.panamaxfurman.internal.transport.TelnetPanamaxFurmanConnection;
import org.openhab.core.config.core.Configuration;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.binding.ThingHandler;

/**
 * Contains fields mapping thing configuration parameters.
 *
 * @author Dave Badia - Initial contribution
 */
public class PanamaxFurmanTelnetHandler extends AbstractPanamaxFurmanHandler implements ThingHandler {

    public PanamaxFurmanTelnetHandler(Thing thing) {
        super(thing);
    }

    @Override
    protected PanamaxFurmanConnection createConnection(Configuration genericConfig) {
        PanamaxFurmanTelnetConfiguration config = genericConfig.as(PanamaxFurmanTelnetConfiguration.class);
        return new TelnetPanamaxFurmanConnection(config.getAddress(), config.getPort());
    }
}
