package io.opentelemetry.api.trace;

public interface Span {
    void setStatus(StatusCode statusCode);
    void recordException(Throwable t);
    Scope makeCurrent();
    void end();
}
