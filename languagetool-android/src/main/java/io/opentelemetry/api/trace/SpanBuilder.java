package io.opentelemetry.api.trace;

import io.opentelemetry.api.common.Attributes;

public interface SpanBuilder {
    SpanBuilder setAllAttributes(Attributes attributes);
    Span startSpan();
}
