package com.app.ecom.dto;

import com.app.ecom.enums.Role;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class AuthResponse {

    private Long userId;
    private String name;
    private String email;
    private Role role;
    private String accessToken;
    private String tokenType;
}
