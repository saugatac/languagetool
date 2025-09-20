package org.languagetool.tools;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;

/**
 * TelemetryProvider: wraps OpenTelemetry and falls back to a no-op span when
 * OpenTelemetry isn't available. This keeps the runtime safe when the OpenTelemetry
 * API is absent or incompatible.
 */
public enum TelemetryProvider {
  INSTANCE;

  private final OpenTelemetry openTelemetry;
  private final Tracer tracer;

  TelemetryProvider() {
    OpenTelemetry otel = null;
    Tracer t = null;
    try {
      otel = GlobalOpenTelemetry.get();
      t = otel.getTracer("LanguageTool-Server");
    } catch (Throwable e) {
      otel = null;
      t = null;
    }
    this.openTelemetry = otel;
    this.tracer = t;
  }

  public OpenTelemetry getOpenTelemetry() {
    return openTelemetry;
  }

  public Span createSpan(String spanName, Attributes attributes) {
    if (tracer == null) {
      return null;
    }
    return tracer.spanBuilder(spanName).setAllAttributes(attributes).startSpan();
  }

  public <T> T createSpan(String spanName, Attributes attributes, TracedFunction<T> fn) throws Exception {
    Span span = createSpan(spanName, attributes);
    if (span == null) {
      return fn.call(span);
    }
    span.setStatus(StatusCode.OK);
    try (Scope scope = span.makeCurrent()) {
      return fn.call(span);
    } catch (Exception ex) {
      span.recordException(ex);
      span.setStatus(StatusCode.ERROR);
      throw ex;
    } finally {
      span.end();
    }
  }

  public <T> T createSpan(String spanName, Attributes attributes, WrappedValue<T> fn) throws Exception {
    Span span = createSpan(spanName, attributes);
    if (span == null) {
      return fn.call();
    }
    span.setStatus(StatusCode.OK);
    try (Scope scope = span.makeCurrent()) {
      return fn.call();
    } catch (Exception ex) {
      span.recordException(ex);
      span.setStatus(StatusCode.ERROR);
      throw ex;
    } finally {
      span.end();
    }
  }

  public void createSpan(String spanName, Attributes attributes, WrappedVoid fn) throws Exception {
    Span span = createSpan(spanName, attributes);
    if (span == null) {
      fn.call();
      return;
    }
    span.setStatus(StatusCode.OK);
    try (Scope scope = span.makeCurrent()) {
      fn.call();
    } catch (Exception ex) {
      span.recordException(ex);
      span.setStatus(StatusCode.ERROR);
      throw ex;
    } finally {
      span.end();
    }
  }
}
