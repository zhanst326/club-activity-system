package com.campus.club.report.controller;
import com.campus.club.common.response.ApiResponse;
import com.campus.club.report.application.ReportService;
import com.campus.club.report.application.ReportCsv;
import com.campus.club.report.dto.ReportDtos.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService service;
    public ReportController(ReportService service){this.service=service;}
    @GetMapping("/options") public ApiResponse<Options> options(){return ApiResponse.success(service.options());}
    @GetMapping public ApiResponse<Report> query(@RequestParam(required=false) Long semesterId,@RequestParam(required=false) Long clubId,@RequestParam(required=false) String type){return ApiResponse.success(service.query(semesterId,clubId,type));}
    @GetMapping("/export") public ResponseEntity<byte[]> export(@RequestParam(required=false) Long semesterId,@RequestParam(required=false) Long clubId,@RequestParam(required=false) String type){return ResponseEntity.ok().contentType(new MediaType("text","csv",StandardCharsets.UTF_8)).header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=club-report.csv").cacheControl(CacheControl.noStore()).body(ReportCsv.encode(service.query(semesterId,clubId,type)).getBytes(StandardCharsets.UTF_8));}
}
