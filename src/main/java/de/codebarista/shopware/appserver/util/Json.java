package de.codebarista.shopware.appserver.util;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectWriter;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.ext.javatime.ser.LocalDateTimeSerializer;
import tools.jackson.databind.ext.javatime.ser.OffsetDateTimeSerializer;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Utility class for JSON serialization compatible with Shopware's date/time format.
 * <p>
 * This utility provides JSON serialization configured to match Shopware Admin API conventions,
 * including the specific date-time format: {@code yyyy-MM-dd'T'HH:mm:ss.SSSxxx}
 */
public class Json {
    private Json() {

    }

    private static final ObjectWriter JSON_WRITER;

    static {
        // Use same format as shopware's admin api
        var dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSxxx");
        // Jackson 3 has built-in java.time support, only the format needs to be customized
        var timeModule = new SimpleModule("ShopwareDateTimeModule");
        timeModule.addSerializer(LocalDateTime.class, new LocalDateTimeSerializer(dateFormatter));
        timeModule.addSerializer(OffsetDateTime.class, new ShopwareOffsetDateTimeSerializer(dateFormatter));
        JSON_WRITER = JsonMapper.builder()
                .addModule(timeModule)
                .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
                .build()
                .writer();
    }

    /**
     * The configuring constructor of {@link OffsetDateTimeSerializer} is protected in Jackson 3.
     */
    private static final class ShopwareOffsetDateTimeSerializer extends OffsetDateTimeSerializer {
        private ShopwareOffsetDateTimeSerializer(DateTimeFormatter formatter) {
            super(OffsetDateTimeSerializer.INSTANCE, false, formatter, JsonFormat.Shape.STRING);
        }
    }

    /**
     * Converts an object to its JSON string representation.
     * <p>
     * Uses Jackson serialization configured for Shopware compatibility.
     * Date/time values are formatted as {@code yyyy-MM-dd'T'HH:mm:ss.SSSxxx}.
     *
     * @param obj the object to serialize
     * @return the JSON string representation, or the error message if serialization fails
     */
    public static String toJson(Object obj) {
        try {
            return JSON_WRITER.writeValueAsString(obj);
        } catch (JacksonException e) {
            return e.getMessage();
        }
    }
}
