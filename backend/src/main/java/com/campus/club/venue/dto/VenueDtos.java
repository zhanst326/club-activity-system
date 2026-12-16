package com.campus.club.venue.dto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;

public final class VenueDtos {
    private VenueDtos() {}
    public record VenueInput(@NotBlank @Size(max=100) String name,
        @NotNull @Positive Integer capacity, @NotNull Boolean isOpen) {}
    public record VenuePatch(@Size(max=100) String name, @Positive Integer capacity, Boolean isOpen) {}
    public record VenueView(long id,String name,int capacity,boolean isOpen) {}
    public record Availability(boolean available,String reason) {}
    public record DraftInput(@NotNull @Positive Long clubId,@NotBlank @Size(max=128) String title,
        @NotBlank @Size(max=32) String type,@NotNull LocalDateTime regStart,@NotNull LocalDateTime regEnd,
        @NotNull LocalDateTime startAt,@NotNull LocalDateTime endAt,@NotNull LocalDateTime checkStart,
        @NotNull LocalDateTime checkEnd,@NotNull @Positive Integer capacity,
        @NotNull @Min(0) @Max(10) Integer points,@NotBlank @Size(max=10000) String description) {}
    public record BookingInput(@Positive Long activityId,@Valid DraftInput draft,
        @NotNull @Positive Long venueId,@NotNull LocalDateTime startAt,@NotNull LocalDateTime endAt) {}
    public record BookingView(long bookingId,long activityId,long venueId,LocalDateTime startAt,LocalDateTime endAt,String status) {}
    public record DraftView(long id,long clubId,String title,String status,int capacity,LocalDateTime startAt,LocalDateTime endAt) {}
    public record Page<T>(List<T> items,long total) {}
}
