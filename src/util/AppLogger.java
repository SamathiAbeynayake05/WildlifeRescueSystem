package util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Date;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

public final class AppLogger {

    private static final Logger LOGGER = Logger.getLogger("WildlifeRescue");

    static {
        try {
            Files.createDirectories(Paths.get("logs"));
            FileHandler handler = new FileHandler("logs/rescue.log", true);
            handler.setFormatter(new Formatter() {
                @Override
                public String format(LogRecord record) {
                    return new Date(record.getMillis()) + " [" + record.getLevel() + "] "
                            + "[" + Thread.currentThread().getName() + "] "
                            + record.getMessage() + System.lineSeparator();
                }
            });
            LOGGER.addHandler(handler);
            LOGGER.setUseParentHandlers(false);
            LOGGER.setLevel(Level.INFO);
        } catch (IOException e) {
            System.out.println("Could not start logging: " + e.getMessage());
        }
    }

    private AppLogger() {
    }

    public static Logger get() {
        return LOGGER;
    }
}