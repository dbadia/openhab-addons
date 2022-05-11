package org.openhab.binding.panamaxfurman.internal.protocol;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.binding.panamaxfurman.internal.protocol.event.PanamaxFurmanStatusUpdateEvent;
import org.openhab.core.types.State;

@NonNullByDefault
public interface ProtocolMapper {
    public @Nullable String buildQueryString(PowerManagerChannel channel, @Nullable Integer outletNumber);

    public @Nullable String buildUpdateString(PowerManagerChannel channel, @Nullable Integer outletNumber,
            State stateToSet);

    public @Nullable PanamaxFurmanStatusUpdateEvent parseUpdate(String data);

}
