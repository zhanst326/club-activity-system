package com.campus.club.activity.domain;

import com.baomidou.mybatisplus.annotation.*;
import java.time.LocalDateTime;

@TableName("t_activity_activity")
public class Activity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long clubId;
    private String title;
    private String type;
    private LocalDateTime regStart;
    private LocalDateTime regEnd;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private LocalDateTime checkStart;
    private LocalDateTime checkEnd;
    private Integer capacity;
    private Integer points;
    private String status;
    private String description;
    private String codeHash;
    private String codeCipher;
    private Long reviewerId;
    private LocalDateTime reviewedAt;
    private String reviewOpinion;
    private LocalDateTime closedAt;
    public Long getId() { return id; }
    public void setId(Long value) { this.id = value; }
    public Long getClubId() { return clubId; }
    public void setClubId(Long value) { this.clubId = value; }
    public String getTitle() { return title; }
    public void setTitle(String value) { this.title = value; }
    public String getType() { return type; }
    public void setType(String value) { this.type = value; }
    public LocalDateTime getRegStart() { return regStart; }
    public void setRegStart(LocalDateTime value) { this.regStart = value; }
    public LocalDateTime getRegEnd() { return regEnd; }
    public void setRegEnd(LocalDateTime value) { this.regEnd = value; }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime value) { this.startAt = value; }
    public LocalDateTime getEndAt() { return endAt; }
    public void setEndAt(LocalDateTime value) { this.endAt = value; }
    public LocalDateTime getCheckStart() { return checkStart; }
    public void setCheckStart(LocalDateTime value) { this.checkStart = value; }
    public LocalDateTime getCheckEnd() { return checkEnd; }
    public void setCheckEnd(LocalDateTime value) { this.checkEnd = value; }
    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer value) { this.capacity = value; }
    public Integer getPoints() { return points; }
    public void setPoints(Integer value) { this.points = value; }
    public String getStatus() { return status; }
    public void setStatus(String value) { this.status = value; }
    public String getDescription() { return description; }
    public void setDescription(String value) { this.description = value; }
    public String getCodeHash() { return codeHash; }
    public void setCodeHash(String value) { this.codeHash = value; }
    public String getCodeCipher() { return codeCipher; }
    public void setCodeCipher(String value) { this.codeCipher = value; }
    public Long getReviewerId() { return reviewerId; }
    public void setReviewerId(Long value) { this.reviewerId = value; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime value) { this.reviewedAt = value; }
    public String getReviewOpinion() { return reviewOpinion; }
    public void setReviewOpinion(String value) { this.reviewOpinion = value; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime value) { this.closedAt = value; }
}
