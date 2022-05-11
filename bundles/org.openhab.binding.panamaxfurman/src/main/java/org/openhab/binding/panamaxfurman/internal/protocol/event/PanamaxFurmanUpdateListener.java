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
package org.openhab.binding.panamaxfurman.internal.protocol.event;

import java.util.EventListener;

import org.eclipse.jdt.annotation.NonNullByDefault;

/**
 * To receive status updates from Power Manager device.
 *
 * @author Dave Badia - Initial contribution
 */
@NonNullByDefault
public interface PanamaxFurmanUpdateListener extends EventListener {
    public void statusUpdateReceived(PanamaxFurmanStatusUpdateEvent event);
}
