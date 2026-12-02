package com.nagarbondhu.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReopenRequest {

    @NotBlank(message = "Reopen reason is required")
    @Size(max = 500, message = "Reopen reason must not exceed 500 characters")
    private String reason;
}
