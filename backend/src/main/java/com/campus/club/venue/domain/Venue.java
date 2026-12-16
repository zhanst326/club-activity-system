package com.campus.club.venue.domain;

import com.baomidou.mybatisplus.annotation.*;
import java.time.LocalDateTime;

@TableName("t_venue_venue")
public class Venue {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private Integer capacity;
    private Boolean isOpen;
    public Long getId() { return id; }
    public void setId(Long value) { this.id = value; }
    public String getName() { return name; }
    public void setName(String value) { this.name = value; }
    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer value) { this.capacity = value; }
    public Boolean getIsOpen() { return isOpen; }
    public void setIsOpen(Boolean value) { this.isOpen = value; }
}
