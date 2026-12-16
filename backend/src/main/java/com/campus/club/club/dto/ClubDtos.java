package com.campus.club.club.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;

/** IF-04～09 and supplemental P-05 queries. Never serialize persistence entities. */
public final class ClubDtos {
    private ClubDtos() {}
    public record RegisterRequest(@NotBlank @Size(max=100) String name,
            @NotBlank @Size(max=32) String category, @NotBlank @Size(max=10000) String intro,
            @Size(max=128) String contact) {}
    public record UpdateRequest(@NotBlank @Size(max=10000) String intro,
            @Size(max=128) String contact) {}
    public record AnnualRequest(@NotBlank @Pattern(regexp="[0-9]{4}-[0-9]{4}") String schoolYear,
            @NotBlank @Size(max=10000) String materials) {}
    public record DecisionRequest(@NotBlank @Pattern(regexp="APPROVED|REJECTED") String decision,
            @Size(max=512) String opinion) {}
    public record ClubView(long id, String name, String category, String intro, String contact,
            String validYear, String status, boolean eligible) {}
    public record ReviewView(long id, long clubId, String clubName, String kind, String schoolYear,
            String materials, String status, String opinion, LocalDateTime submittedAt,
            LocalDateTime reviewedAt) {}
    public record Submission(long clubId, long reviewId, String status) {}
    public record DecisionResult(String status, String validYear, String reviewStatus) {}
    public record Page<T>(List<T> items, long total, int page, int pageSize) {}
}
