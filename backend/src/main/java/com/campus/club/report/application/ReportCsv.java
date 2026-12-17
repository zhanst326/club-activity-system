package com.campus.club.report.application;
import com.campus.club.report.dto.ReportDtos.*;
import java.util.*;
public final class ReportCsv {
    private ReportCsv(){}
    static String cell(Object value){String s=value==null?"":value.toString();String trimmed=s.stripLeading();if(!trimmed.isEmpty()&&"=+-@".indexOf(trimmed.charAt(0))>=0&&!(value instanceof Number)||s.startsWith("\t")||s.startsWith("\r")||s.startsWith("\n"))s="'"+s;return "\""+s.replace("\"","\"\"")+"\"";}
    private static void row(StringBuilder b,Object... values){b.append(String.join(",",Arrays.stream(values).map(ReportCsv::cell).toList())).append("\r\n");}
    private static void metric(StringBuilder b,String scope,String name,Metrics m){row(b,scope,name,m.activityCount(),m.registrationCount(),m.checkinCount(),m.netPoints(),m.reviewCount(),m.avgRating()==null?"未评价":m.avgRating());}
    public static String encode(Report report){var b=new StringBuilder("\uFEFF");var f=report.filters();row(b,"学期ID",f.semesterId()==null?"全部":f.semesterId(),"社团ID",f.clubId()==null?"授权范围全部":f.clubId(),"活动类型",f.type()==null?"全部":f.type());row(b,"维度","名称","活动数","报名人次","签到人次","净积分","评价数","平均评分");metric(b,"总计","当前筛选",report.metrics());for(var g:report.byClub())metric(b,"社团",g.name(),g.metrics());for(var g:report.byType())metric(b,"类型",g.name(),g.metrics());for(var g:report.bySemester())metric(b,"学期",g.name(),g.metrics());for(var i:report.items())metric(b,"活动",i.activityId()+" "+i.title(),i.metrics());return b.toString();}
}
