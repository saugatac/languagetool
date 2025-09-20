package io.opentelemetry.api.common;

public final class Attributes {
    public static Attributes empty() { return new Attributes(); }

    public static AttributesBuilder builder() { return new AttributesBuilder(); }
}
