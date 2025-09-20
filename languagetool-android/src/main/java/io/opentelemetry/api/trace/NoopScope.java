package io.opentelemetry.api.trace;

public final class NoopScope implements Scope {
    @Override
    public void close() {}
}
