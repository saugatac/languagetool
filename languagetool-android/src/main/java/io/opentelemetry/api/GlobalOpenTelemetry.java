package io.opentelemetry.api;

public final class GlobalOpenTelemetry {
    private static final OpenTelemetry INSTANCE = new NoopOpenTelemetry();

    private GlobalOpenTelemetry() {}

    public static OpenTelemetry get() {
        return INSTANCE;
    }
}
