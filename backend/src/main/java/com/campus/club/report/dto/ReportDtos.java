package com.campus.club.report.dto;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
public final class ReportDtos {
    private ReportDtos() {}
    public record Option(long id,String name) {}
    public record Filters(Long semesterId,Long clubId,String type) {}
    public record Options(List<Option> semesters,List<Option> clubs,List<String> types) {}
    public record Metrics(long activityCount,long registrationCount,long checkinCount,long netPoints,long reviewCount,long ratingSum,BigDecimal avgRating) {}
    public record Item(long activityId,long clubId,String clubName,String title,String type,LocalDateTime startAt,Long semesterId,String semesterName,Metrics metrics) {}
    public record Group(String key,String name,Metrics metrics) {}
    public record Report(Filters filters,Metrics metrics,List<Item> items,List<Group> byClub,List<Group> byType,List<Group> bySemester) {}
}
