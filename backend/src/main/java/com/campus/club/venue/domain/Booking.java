package com.campus.club.venue.domain;

import com.baomidou.mybatisplus.annotation.*;
import java.time.LocalDateTime;

@TableName("t_venue_booking")
public class Booking {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long activityId;
    private Long venueId;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private String status;
    public Long getId() { return id; }
    public void setId(Long value) { this.id = value; }
    public Long getActivityId() { return activityId; }
    public void setActivityId(Long value) { this.activityId = value; }
    public Long getVenueId() { return venueId; }
    public void setVenueId(Long value) { this.venueId = value; }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime value) { this.startAt = value; }
    public LocalDateTime getEndAt() { return endAt; }
    public void setEndAt(LocalDateTime value) { this.endAt = value; }
    public String getStatus() { return status; }
    public void setStatus(String value) { this.status = value; }
}
