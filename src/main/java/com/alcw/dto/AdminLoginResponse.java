package com.alcw.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdminLoginResponse {
    private String message;
    private String username;
    private String token;
    private String email;
    private String name;
    private String picture;
    private Long expiresAt;

    public AdminLoginResponse(String message, String username, String token) {
        this.message = message;
        this.username = username;
        this.token = token;
    }
}
