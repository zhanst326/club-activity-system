package com.campus.club.review.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

public final class ReviewDtos {
    private ReviewDtos() {}
    public record SubmitRequest(@NotNull @Min(1) @Max(5) Integer rating,
                                @Size(max=1000) String comment) {}
    public record VisibilityRequest(@NotNull Boolean visible) {}
    public record ActivityOption(long id, String title, String clubName, boolean reviewed) {}
    public record Page<T>(List<T> items, long total, int page, int size) {}
    public record Submitted(long reviewId, String status) {}
    public record OwnReview(int rating, String comment, boolean visible) {}
    // No user ID, name, student number, or submission timestamp in feedback DTOs.
    public record Comment(Long reviewId, int rating, String comment, boolean visible) {}
    public record Feedback(BigDecimal avg, long count, List<Comment> maskedComments,
                           long commentTotal, int page, int size) {}
    public record VisibilityResult(long reviewId, boolean visible) {}
}
