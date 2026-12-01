package com.sheep_herding;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;

/**
 * Centralized configuration loader backed by Gson.
 * Supports both flat keys ("l_sep") and dot-separated nested keys ("dog.l_sep").
 */
public class Params {
    private final Map<String, Object> values;

    public Params(String filePath) {
        try {
            String content = Files.readString(Path.of(filePath));
            Type mapType = new TypeToken<>() {}.getType();
            Map<String, Object> parsed = new Gson().fromJson(content, mapType);
            this.values = (parsed != null) ? parsed : Collections.emptyMap();
        } catch (IOException e) {
            throw new RuntimeException("Failed to read parameter file: " + filePath, e);
        }
    }

    /**
     * Resolves flat keys ("l_sep") or nested dot-separated keys ("dog.l_sep").
     */
    private Object resolve(String key) {
        if (values.containsKey(key)) {
            return values.get(key);
        }
        if (key.contains(".")) {
            String[] parts = key.split("\\.");
            Object current = values;
            for (String part : parts) {
                if (current instanceof Map<?, ?> map && map.containsKey(part)) {
                    current = map.get(part);
                } else {
                    return null;
                }
            }
            return current;
        }
        return null;
    }

    public boolean has(String key) {
        return resolve(key) != null;
    }

    public Map<String, Object> getAll() {
        return Collections.unmodifiableMap(values);
    }

    // --- Double getters ---

    public double getDouble(String key) {
        return getDouble(key, null);
    }

    public double getDouble(String key, Double defaultValue) {
        Object val = resolve(key);
        if (val == null) {
            if (defaultValue != null) {
                return defaultValue;
            }
            throw new IllegalArgumentException("Missing required double parameter in JSON: " + key);
        }
        if (val instanceof Number number) {
            return number.doubleValue();
        }
        throw new IllegalArgumentException("Parameter '" + key + "' is not a valid number: " + val);
    }

    // --- Integer getters ---

    public int getInt(String key) {
        return getInt(key, null);
    }

    public int getInt(String key, Integer defaultValue) {
        Object val = resolve(key);
        if (val == null) {
            if (defaultValue != null) {
                return defaultValue;
            }
            throw new IllegalArgumentException("Missing required integer parameter in JSON: " + key);
        }
        if (val instanceof Number number) {
            return number.intValue();
        }
        throw new IllegalArgumentException("Parameter '" + key + "' is not a valid integer: " + val);
    }

    // --- Boolean getters ---

    public boolean getBoolean(String key) {
        return getBoolean(key, null);
    }

    public boolean getBoolean(String key, Boolean defaultValue) {
        Object val = resolve(key);
        if (val == null) {
            if (defaultValue != null) {
                return defaultValue;
            }
            throw new IllegalArgumentException("Missing required boolean parameter in JSON: " + key);
        }
        if (val instanceof Boolean bool) {
            return bool;
        }
        throw new IllegalArgumentException("Parameter '" + key + "' is not a valid boolean: " + val);
    }

    // --- String getters ---

    public String getString(String key) {
        return getString(key, null);
    }

    public String getString(String key, String defaultValue) {
        Object val = resolve(key);
        if (val == null) {
            if (defaultValue != null) {
                return defaultValue;
            }
            throw new IllegalArgumentException("Missing required string parameter in JSON: " + key);
        }
        return val.toString();
    }
}