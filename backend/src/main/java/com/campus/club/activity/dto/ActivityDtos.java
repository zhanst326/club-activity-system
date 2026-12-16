package com.campus.club.activity.dto;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;
public final class ActivityDtos {
    private ActivityDtos() {}
    public record ActivityInput(@NotBlank @Size(max=128) String title,
        @NotBlank @Size(max=32) String type, @NotNull LocalDateTime regStart,
        @NotNull LocalDateTime regEnd,@NotNull LocalDateTime startAt,@NotNull LocalDateTime endAt,
        @NotNull LocalDateTime checkStart,@NotNull LocalDateTime checkEnd,
        @NotNull @Positive Integer capacity,@NotNull @Min(0) @Max(10) Integer points,
        @Positive Long bookingId,@NotBlank @Size(max=10000) String description) {}
    public record Decision(@NotBlank @Pattern(regexp="APPROVED|REJECTED") String decision,@Size(max=512) String opinion) {}
    public record ActivityView(long id,long clubId,String clubName,String title,String type,String description,
        LocalDateTime regStart,LocalDateTime regEnd,LocalDateTime startAt,LocalDateTime endAt,
        LocalDateTime checkStart,LocalDateTime checkEnd,int capacity,int points,String status,String phase,
        Long bookingId,String bookingStatus,String venueName,long remaining,String reviewOpinion) {}
    public record Transition(long activityId,String status,String bookingStatus) {}
    public record Page<T>(List<T> items,long total,int page,int size) {}
    public record MessageView(long id,String content,String objectType,long objectId,LocalDateTime createdAt,boolean read,String link) {}
    public record ShareLink(String link) {}
    public record CheckCode(String code) {}
}
