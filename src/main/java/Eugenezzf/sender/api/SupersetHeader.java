package Eugenezzf.sender.api;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SupersetHeader(
        @JsonProperty("notification_format")
        String notificationFormat
) {
}