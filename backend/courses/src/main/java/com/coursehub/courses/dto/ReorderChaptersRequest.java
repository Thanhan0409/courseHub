package com.coursehub.courses.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record ReorderChaptersRequest(
        @NotEmpty List<@NotNull Long> orderedChapterIds) {
}
