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

import java.util.regex.Matcher;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanConnectionBrokenEvent;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanConnectionEstablishedEvent;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanConnectivityEvent;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanConnectivityListener;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanInformationReceivedEvent;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanInformationReceivedListener;
import org.openhab.binding.panamaxfurman.internal.transport.PanamaxFurmanConnection;
import org.openhab.core.config.core.Configuration;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.thing.binding.BaseThingHandler;
import org.openhab.core.types.Command;
import org.openhab.core.types.RefreshType;
import org.openhab.core.types.State;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The {@link PanamaxFurmanHandler} is responsible for handling commands, which are
 * sent to one of the channels.
 *
 * @author Dave Badia - Initial contribution
 */
@NonNullByDefault
public abstract class PanamaxFurmanAbstractHandler extends BaseThingHandler
        implements PanamaxFurmanConnectivityListener, PanamaxFurmanInformationReceivedListener {

    private final Logger logger = LoggerFactory.getLogger(PanamaxFurmanAbstractHandler.class);
    private final PanamaxFurmanConnection connection;

    public PanamaxFurmanAbstractHandler(Thing thing) {
        super(thing);
        this.connection = createConnection(getConfig());

        this.connection.addConnectivityListener(this);
        this.connection.addInformationReceivedListener(this);
    }

    protected abstract PanamaxFurmanConnection createConnection(Configuration genericConfig);

    @Override
    public void initialize() {
        updateStatus(ThingStatus.UNKNOWN);

        // Initialize in the background
        scheduler.execute(() -> {
            // If the power query request has not been sent, the connection to the
            // PM has failed. So update its status to OFFLINE.
            if (!connection.sendQuery("outlet1#power")) {
                updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.COMMUNICATION_ERROR); // TODO: exception and add
                                                                                          // detail and debug stack vs
                                                                                          // warn
            } else {
                // If the power query has succeeded, the AVR status is ONLINE.
                updateStatus(ThingStatus.ONLINE);
                // Then send a power query for the rest of the outlets
                for (int i = 2; i < PanamaxFurmanConstants.MAX_DEVICE_OUTLET_COUNT; i++) {
                    connection.sendQuery("outlet" + i + "#power");
                }
            }
        });

        // TODO: Logging to INFO should be avoided normally.
        // See https://www.openhab.org/docs/developer/guidelines.html#f-logging

        // TODO: Note: When initialization can NOT be done set the status with more details for further
        // analysis. See also class ThingStatusDetail for all available status details.
        // Add a description to give user information to understand why thing does not work as expected. E.g.
        // updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.CONFIGURATION_ERROR,
        // "Can not access device as username and/or password are invalid");
    }

    /**
     * Invoked when the user wants to send a command to the Power Manager
     */
    @Override
    public void handleCommand(ChannelUID channelUID, Command command) {
        boolean transmissionSent = false;
        boolean supportedChannel = true; // TODO: have a list of supported commands/channels in connection? if
                                         // (channelUID.getId().contains(POWER_CHANNEL)) {
        if (supportedChannel) {
            if (command == RefreshType.REFRESH) {
                transmissionSent = connection.sendQuery(channelUID);
            } else {
                transmissionSent = connection.sendUpdateCommand(channelUID, command);
            }
        }

        // If the command is supported and has not been sent, the device is Offline
        if (supportedChannel && !transmissionSent) {
            // TODO: what? // right?
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void onEvent(PanamaxFurmanConnectivityEvent event) { // TODO: onConnectivityEvent
        if (event instanceof PanamaxFurmanConnectionEstablishedEvent) {
            updateStatus(ThingStatus.ONLINE);
        } else if (event instanceof PanamaxFurmanConnectionBrokenEvent) {
            String errorDetail = ((PanamaxFurmanConnectionBrokenEvent) event).getErrorDetail();
            updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.COMMUNICATION_ERROR, errorDetail);
        } else {
            logger.error("Unhandled PanamaxFurmanConnectivityEvent of {}", event.getClass());
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void informationReceived(PanamaxFurmanInformationReceivedEvent event) { // TODO: onInformationReceived
        State state = event.getState();
        if (state != null) {
            updateState(event.getChannelString(), state);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void dispose() {
        connection.closeConnectionAndStreams();
        super.dispose();
    }

    // TODO: keep?
    // @Override
    // public void stateChanged(String channelID, State state) {
    // logger.debug("Received state {} for channelID {}", state, channelID);
    //
    // // Don't flood the log with thing 'updated: ONLINE' each time a single channel changed
    // if (this.getThing().getStatus() != ThingStatus.ONLINE) {
    // updateStatus(ThingStatus.ONLINE);
    // }
    // updateState(channelID, state);
    // }

    // @Override
    // public void connectionError(String errorMessage) {
    // if (this.getThing().getStatus() != ThingStatus.OFFLINE) {
    // // Don't flood the log with thing 'updated: OFFLINE' when already offline
    // updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.COMMUNICATION_ERROR, errorMessage);
    // }
    // connector.dispose();
    // retryJob = scheduler.schedule(this::createConnection, RETRY_TIME_SECONDS, TimeUnit.SECONDS);
    // }

    /**
     * Build the channelUID from the channel name and the outlet number.
     */
    public static String getChannelUID(String channelName, int outlet) {
        return String.format(PanamaxFurmanConstants.GROUP_CHANNEL_PATTERN, outlet, channelName);
    }

    /**
     * @return the outlet number or null if the outlet was not present or could not be extracted from the channelUID.
     */
    public static @Nullable Integer getOutletFromChannelUID(ChannelUID channelUID) {
        return getOutletFromChannelUID(channelUID.getId());
    }

    public static @Nullable Integer getOutletFromChannelUID(String channelString) {
        Integer outletNumber = null;

        Matcher matcher = PanamaxFurmanConstants.GROUP_CHANNEL_OUTLET_PATTERN.matcher(channelString);
        if (matcher.find()) {
            try {
                outletNumber = Integer.valueOf(matcher.group(1));
            } catch (NumberFormatException e) {
                LoggerFactory.getLogger(PanamaxFurmanAbstractHandler.class).warn(
                        "Caught exception trying to parse outlet number from '" + channelString + "' {}",
                        e.getMessage());
            }
            if (outletNumber == null) {
                LoggerFactory.getLogger(PanamaxFurmanAbstractHandler.class)
                        .warn("Could not parse outlet number from '" + channelString + "'");
            }
        }
        return outletNumber;
    }
}
