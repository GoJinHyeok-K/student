package com.example.eduhub.enrollment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 수료 처리할 사원 id 목록 (FR-08). 빈 목록은 400. */
public record CompletionRequest(
    @Schema(example = "[1, 2]") @NotEmpty @Size(max = 1000) List<@NotNull Long> employeeIds) {}
