package com.sheep_herding;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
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
            this.values = (parsed != null) ? parsed : new LinkedHashMap<>();
        } catch (IOException e) {
            throw new RuntimeException("Failed to read parameter file: " + filePath, e);
        }
    }

    /** Deep copy constructor: the copy can be mutated without touching the original. */
    public Params(Params other) {
        this.values = deepCopy(other.values);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> deepCopy(Map<String, Object> source) {
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            Object value = entry.getValue();
            copy.put(entry.getKey(), (value instanceof Map) ? deepCopy((Map<String, Object>) value) : value);
        }
        return copy;
    }

    /**
     * Sets a flat ("l_sep") or nested ("dog.l_sep") key, creating intermediate maps
     * as needed. Only affects this instance, never the JSON file on disk.
     */
    @SuppressWarnings("unchecked")
    public Params set(String key, Object value) {
        String[] parts = key.split("\\.");
        Map<String, Object> current = this.values;
        for (int i = 0; i < parts.length - 1; i++) {
            Object child = current.get(parts[i]);
            if (!(child instanceof Map)) {
                child = new LinkedHashMap<String, Object>();
                current.put(parts[i], child);
            }
            current = (Map<String, Object>) child;
        }
        current.put(parts[parts.length - 1], value);
        return this;
    }

    /** Returns a modified copy; the receiver is left untouched. */
    public Params with(String key, Object value) {
        return new Params(this).set(key, value);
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