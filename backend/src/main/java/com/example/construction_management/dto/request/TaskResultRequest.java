package com.example.construction_management.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskResultRequest {
    @Size(max = 5000, message = "Kết quả tối đa 5000 ký tự")
    private String result;

    private String note;

    @Min(value = 0, message = "INVALID_INPUT")
    @Max(value = 100, message = "INVALID_INPUT")
    private Integer progress;

    /** Người được giao chỉ tự đặt được ba trạng thái này; chuỗi rỗng là giữ nguyên. */
    @Pattern(regexp = "|IN_PROGRESS|REVIEW|COMPLETED", message = "INVALID_INPUT")
    private String status;
}
