package com.campus.club.participation.dto;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;
public final class ParticipationDtos {
    private ParticipationDtos() {}
    public record CheckRequest(@NotBlank @Pattern(regexp="[0-9]{8}") String code) {}
    public record QuotaInput(@NotNull @Positive Integer newCapacity) {}
    public record Decision(@NotBlank @Pattern(regexp="APPROVED|REJECTED") String decision,@Size(max=512) String opinion) {}
    public record Registration(long id,long activityId,String title,String status,LocalDateTime registeredAt,LocalDateTime cancelledAt,boolean checked,String activityStatus) {}
    public record StudentState(boolean registered,boolean checked,long remaining,Long registrationId,Long checkinId,String status) {}
    public record Member(long registrationId,long userId,String studentNo,String name,LocalDateTime registeredAt,LocalDateTime checkedAt) {}
    public record Summary(long activityId,String status,long registered,long checked,int points) {}
    public record Quota(long id,long activityId,String title,int oldCapacity,int newCapacity,String status,String opinion,LocalDateTime submittedAt,LocalDateTime reviewedAt,long requestId,int capacity) {}
    public record Page<T>(List<T> items,long total,int page,int size) {}
}
