package io.opentelemetry.api;

import io.opentelemetry.api.trace.NoopTracer;
import io.opentelemetry.api.trace.Tracer;

public final class NoopOpenTelemetry implements OpenTelemetry {
    private final Tracer tracer = new NoopTracer();

    @Override
    public Tracer getTracer(String name) {
        return tracer;
    }
}
