package vbs.com.expensetracker.dto;

import org.springframework.data.domain.Page;
import java.util.List;

// An explicit response shape keeps our API independent of Spring's internal Page JSON format.
// Only the requested page's DTOs are included; totals describe all matching expenses.
public record PageResponse<T>(List<T> content, int page, int size,
                              long totalElements, int totalPages) {
    public static <T> PageResponse<T> from(Page<T> result) {
        return new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }
}
