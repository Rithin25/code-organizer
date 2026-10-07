package com.codeorganizer.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SolutionRequest {

    @Size(max = 4000, message = "Description cannot exceed 4000 characters")
    private String description;

    @Size(max = 8000, message = "Code cannot exceed 8000 characters")
    private String code;

    private Long version;
}
