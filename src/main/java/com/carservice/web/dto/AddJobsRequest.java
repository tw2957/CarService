package com.carservice.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record AddJobsRequest(
        @NotEmpty List<@NotNull @Valid AddJobRequest> jobs
) {
}
