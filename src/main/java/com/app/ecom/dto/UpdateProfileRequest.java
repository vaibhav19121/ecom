package com.app.ecom.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The only fields a customer can change themselves. Email and role change through other flows. */
public record UpdateProfileRequest(
    @NotBlank(message = "Enter your full name.")
    @Size(min = 2, max = 80, message = "Enter your full name.")
    String name,

    @Pattern(regexp = "^\\s*$|^\\s*[+\\d][\\d\\s-]{7,16}\\s*$", message = "Enter a valid phone number.")
    String phone
) {
}
