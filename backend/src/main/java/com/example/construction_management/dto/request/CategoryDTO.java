package com.example.construction_management.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CategoryDTO {

    @NotBlank(message = "CATEGORY_NAME_INVALID")
    @Size(max = 100, message = "CATEGORY_NAME_INVALID")
    private String name;
}