package com.campus.club.credit.dto;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.List;

public final class CreditDtos {
    private CreditDtos() {}
    public record Semester(long id, String name, LocalDate startDate, LocalDate endDate) {}
    public record Item(long id, long activityId, String title, LocalDateTime startAt,
                       int points, String kind, Long originalId, LocalDateTime recognizedAt,
                       String reason, boolean reversed) {}
    public record Summary(Long semesterId, long netPoints, List<Item> items, long total, int page, int size) {}
    public record Evidence(long activityId, String title, long userId, String studentNo, String name,
                           int approvedPoints, LocalDateTime checkedAt, boolean eligible,
                           Long originalId, Integer originalPoints, String originalKind, boolean reversed) {}
    public record Page<T>(List<T> items, long total, int page, int size) {}
    public record CorrectionRequest(@NotNull @Positive Long activityId, @NotNull @Positive Long userId,
                                    @NotBlank @Pattern(regexp="REVERSAL|SUPPLEMENT") String kind,
                                    @Positive Long originalId, @NotBlank @Size(max=512) String reason) {}
    public record CorrectionResult(long recordId, long netPoints, Long semesterId) {}
}
