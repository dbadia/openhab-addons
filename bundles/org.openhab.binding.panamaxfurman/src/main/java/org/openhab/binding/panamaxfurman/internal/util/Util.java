package org.openhab.binding.panamaxfurman.internal.util;

import java.io.Closeable;
import java.io.IOException;

import org.eclipse.jdt.annotation.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Util {
    private final static Logger logger = LoggerFactory.getLogger(Util.class);

    public static void closeQuietly(@Nullable Closeable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (IOException e) {
            logger.warn("Got exception during close of {}", closeable.getClass(), e);
        }
    }

}