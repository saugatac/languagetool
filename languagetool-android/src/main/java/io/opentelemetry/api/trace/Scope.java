package io.opentelemetry.api.trace;

public interface Scope extends AutoCloseable {
    @Override
    void close();
}
