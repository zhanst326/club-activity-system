package com.campus.club.club.domain;

import com.baomidou.mybatisplus.annotation.*;
import java.time.LocalDateTime;

@TableName("t_club_club")
public class Club {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String category;
    private String intro;
    private String contact;
    private Long leaderId;
    private String validYear;
    private String status;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getIntro() { return intro; }
    public void setIntro(String intro) { this.intro = intro; }
    public String getContact() { return contact; }
    public void setContact(String contact) { this.contact = contact; }
    public Long getLeaderId() { return leaderId; }
    public void setLeaderId(Long leaderId) { this.leaderId = leaderId; }
    public String getValidYear() { return validYear; }
    public void setValidYear(String validYear) { this.validYear = validYear; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
