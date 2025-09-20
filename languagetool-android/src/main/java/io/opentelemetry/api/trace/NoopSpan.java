package io.opentelemetry.api.trace;

public final class NoopSpan implements Span {
    @Override
    public void setStatus(StatusCode statusCode) {}

    @Override
    public void recordException(Throwable t) {}

    @Override
    public Scope makeCurrent() { return new NoopScope(); }

    @Override
    public void end() {}
}
