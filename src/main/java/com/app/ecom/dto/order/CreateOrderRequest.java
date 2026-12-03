package com.app.ecom.dto.order;

import com.app.ecom.enums.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Same rules as the storefront's checkout.schema.ts. */
public record CreateOrderRequest(
    @NotNull(message = "Please provide a complete delivery address.") @Valid Address shippingAddress,
    @NotNull(message = "Choose a payment method.") PaymentMethod paymentMethod,
    @NotBlank(message = "Missing cart version.") String cartVersion
) {

    public record Address(
        @NotBlank(message = "Enter the recipient’s full name.") @Size(min = 2, max = 80, message = "Enter the recipient’s full name.")
        String fullName,
        @NotBlank(message = "Enter a valid Indian mobile number.")
        @Pattern(regexp = "^\\s*(\\+91[\\s-]?)?[6-9]\\d{4}[\\s-]?\\d{5}\\s*$", message = "Enter a valid Indian mobile number.")
        String phone,
        @NotBlank(message = "Enter house / flat and street.") @Size(min = 3, max = 120, message = "Enter house / flat and street.")
        String line1,
        @Size(max = 120) String line2,
        @NotBlank(message = "Enter a city.") @Size(min = 2, max = 60, message = "Enter a city.")
        String city,
        @NotBlank(message = "Select a state.") @Pattern(regexp = INDIAN_STATES, message = "Select a state.")
        String state,
        @NotBlank(message = "Enter a 6-digit PIN code.") @Pattern(regexp = "^\\s*[1-9]\\d{5}\\s*$", message = "Enter a 6-digit PIN code.")
        String pincode
    ) {
    }

    /** Matches INDIAN_STATES in checkout.constants.ts. */
    public static final String INDIAN_STATES = "^(Andaman and Nicobar Islands|Andhra Pradesh|Arunachal Pradesh|Assam|Bihar"
        + "|Chandigarh|Chhattisgarh|Dadra and Nagar Haveli and Daman and Diu|Delhi|Goa|Gujarat|Haryana|Himachal Pradesh"
        + "|Jammu and Kashmir|Jharkhand|Karnataka|Kerala|Ladakh|Lakshadweep|Madhya Pradesh|Maharashtra|Manipur|Meghalaya"
        + "|Mizoram|Nagaland|Odisha|Puducherry|Punjab|Rajasthan|Sikkim|Tamil Nadu|Telangana|Tripura|Uttar Pradesh"
        + "|Uttarakhand|West Bengal)$";
}
