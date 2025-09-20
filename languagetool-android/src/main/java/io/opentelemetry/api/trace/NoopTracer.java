package io.opentelemetry.api.trace;

import io.opentelemetry.api.common.Attributes;

public final class NoopTracer implements Tracer {
    @Override
    public SpanBuilder spanBuilder(String name) {
        return new NoopSpanBuilder();
    }

    private static final class NoopSpanBuilder implements SpanBuilder {
        @Override
        public SpanBuilder setAllAttributes(Attributes attributes) { return this; }

        @Override
        public Span startSpan() { return new NoopSpan(); }
    }
}
