package nl.pitstop.infrastructure.messaging;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.EnumNamingStrategies;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Serializer used for all messages.
 *
 * <p>Wire format (see {@code contracts/message-catalog.md}):
 * <ul>
 *   <li>camelCase property names: the record component names are used as-is;</li>
 *   <li>unknown properties are ignored, so a consumer can declare only the fields it needs (each
 *       service has its own, trimmed-down event records);</li>
 *   <li>dates as ISO-8601 strings, not timestamps; {@code LocalDateTime} has no offset
 *       ({@code 2026-11-26T08:00:00});</li>
 *   <li>enums as camelCase strings, e.g. {@code IN_PROGRESS} becomes {@code "inProgress"}.</li>
 * </ul>
 *
 * <p>The {@link JsonMapper} is immutable and thread-safe, so a single shared instance is used.
 */
public final class MessageSerializer {

    // Several of these settings equal the Jackson 3 defaults; they are set explicitly because they are
    // part of the wire contract and must not change silently with a Jackson upgrade.
    private static final JsonMapper JSON_MAPPER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enumNamingStrategy(EnumNamingStrategies.LOWER_CAMEL_CASE)
            // Keep the declaration order of the record components (messageId and messageType first),
            // which makes the JSON easier to read than Jackson 3's default alphabetical order.
            .disable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
            .build();

    private MessageSerializer() {
    }

    /** Serialize an object to a JSON string. */
    public static String serialize(Object value) {
        return JSON_MAPPER.writeValueAsString(value);
    }

    /** Deserialize JSON into an instance of the given type, typically a message record. */
    public static <T> T deserialize(String json, Class<T> type) {
        return JSON_MAPPER.readValue(json, type);
    }

    /** Deserialize JSON into a tree, for a consumer that inspects the body before it picks a type. */
    public static JsonNode deserialize(String json) {
        return JSON_MAPPER.readTree(json);
    }

    /** The shared, preconfigured mapper, for callers that need more control (e.g. indented output). */
    public static JsonMapper jsonMapper() {
        return JSON_MAPPER;
    }
}
