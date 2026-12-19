package com.shadowHunterRolesPlugin.config;

/**
 * 配置键声明，集中维护路径、默认值、取值范围和说明。
 * <p>{@link #resolve(Object)} 不抛异常，缺失或类型不符时回落默认值，数值越界时夹取到范围内。
 */
public final class ConfigKey<T> {

    private final String path;
    private final T defaultValue;
    private final T min;
    private final T max;
    private final String description;

    private ConfigKey(String path, T defaultValue, T min, T max, String description) {
        if (path == null || path.trim().isEmpty()) {
            throw new IllegalArgumentException("Config key path cannot be null or empty.");
        }
        if (defaultValue == null) {
            throw new IllegalArgumentException("Config key '" + path + "' needs a default value.");
        }
        this.path = path;
        this.defaultValue = defaultValue;
        this.min = min;
        this.max = max;
        this.description = description != null ? description : "";
    }

    /** 创建整数配置键，越界时夹取到 {@code [min, max]}，非数字时回落默认值。 */
    public static ConfigKey<Integer> integer(String path, int defaultValue, int min, int max, String description) {
        if (min > max) {
            throw new IllegalArgumentException("Config key '" + path + "': min > max.");
        }
        if (defaultValue < min || defaultValue > max) {
            throw new IllegalArgumentException("Config key '" + path + "': default " + defaultValue
                    + " is outside " + min + "-" + max + ".");
        }
        return new ConfigKey<>(path, defaultValue, min, max, description);
    }

    /** 创建字符串配置键，缺失或非字符串时回落默认值。 */
    public static ConfigKey<String> text(String path, String defaultValue, String description) {
        return new ConfigKey<>(path, defaultValue, null, null, description);
    }

    /** 创建布尔配置键，缺失或非布尔值时回落默认值。 */
    public static ConfigKey<Boolean> bool(String path, boolean defaultValue, String description) {
        return new ConfigKey<>(path, defaultValue, null, null, description);
    }

    public String getPath() {
        return path;
    }

    public T getDefaultValue() {
        return defaultValue;
    }

    public T getMin() {
        return min;
    }

    public T getMax() {
        return max;
    }

    public String getDescription() {
        return description;
    }

    /**
     * 将原始配置值归一到目标类型与范围，不抛异常。
     *
     * @param raw 原始配置值，可为 null
     * @return 归一结果
     */
    @SuppressWarnings("unchecked")
    public Resolution<T> resolve(Object raw) {
        if (defaultValue instanceof Integer) {
            if (!(raw instanceof Number number)) {
                return fallback(raw);
            }
            int value = number.intValue();
            int clamped = Math.clamp(value, (Integer) min, (Integer) max);
            return new Resolution<>((T) Integer.valueOf(clamped), false, clamped != value, raw);
        }
        if (defaultValue instanceof Boolean) {
            if (!(raw instanceof Boolean flag)) {
                return fallback(raw);
            }
            return new Resolution<>((T) flag, false, false, raw);
        }
        if (raw instanceof String text) {
            return new Resolution<>((T) text, false, false, raw);
        }
        return fallback(raw);
    }

    private Resolution<T> fallback(Object raw) {
        return new Resolution<>(defaultValue, true, false, raw);
    }

    @Override
    public String toString() {
        return "ConfigKey(" + path + ", default=" + defaultValue + ")";
    }

    /** 配置值的归一结果。 */
    public static final class Resolution<T> {

        private final T value;
        private final boolean defaultValueUsed;
        private final boolean clamped;
        private final Object raw;

        private Resolution(T value, boolean defaultValueUsed, boolean clamped, Object raw) {
            this.value = value;
            this.defaultValueUsed = defaultValueUsed;
            this.clamped = clamped;
            this.raw = raw;
        }

        public T getValue() {
            return value;
        }

        public boolean isDefaultValueUsed() {
            return defaultValueUsed;
        }

        public boolean isClamped() {
            return clamped;
        }

        public Object getRaw() {
            return raw;
        }
    }
}
