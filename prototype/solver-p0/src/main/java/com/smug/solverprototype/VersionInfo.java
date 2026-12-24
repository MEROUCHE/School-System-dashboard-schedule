package com.smug.solverprototype;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public final class VersionInfo {

    private static final Properties PROPERTIES = load();

    private VersionInfo() {
    }

    private static Properties load() {
        Properties properties = new Properties();
        try (InputStream in = VersionInfo.class.getResourceAsStream("/prototype.properties")) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read prototype.properties", e);
        }
        return properties;
    }

    public static String prototypeVersion() {
        return PROPERTIES.getProperty("prototype.version", "unknown");
    }

    public static String timefoldVersion() {
        return PROPERTIES.getProperty("timefold.version", "unknown");
    }
}
