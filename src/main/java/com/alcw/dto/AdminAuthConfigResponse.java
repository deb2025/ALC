package com.alcw.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AdminAuthConfigResponse {
    private boolean googleEnabled;
    private String googleClientId;
    private boolean legacyLoginEnabled;
}
