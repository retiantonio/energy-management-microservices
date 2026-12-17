package com.retiantonio.customer_support_service.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SendMessageRequest(

        @NotBlank(message = "Message text is required.")
        @Size(max = 1000, message = "Message must be at most 1000 characters.")
        @Schema(example = "How can I see my consumption?")
        String text

) {}
