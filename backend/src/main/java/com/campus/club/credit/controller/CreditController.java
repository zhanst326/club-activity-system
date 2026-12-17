package com.campus.club.credit.controller;

import com.campus.club.common.response.ApiResponse;
import com.campus.club.credit.application.CreditService;
import com.campus.club.credit.dto.CreditDtos.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api")
public class CreditController {
    private final CreditService service;
    public CreditController(CreditService service){this.service=service;}
    @GetMapping("/me/credits/semesters")
    public ApiResponse<List<Semester>> semesters(){return ApiResponse.success(service.semesters());}
    @GetMapping("/me/credits")
    public ApiResponse<Summary> mine(@RequestParam(required=false) Long semesterId,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.success(service.mine(semesterId,page,size));}
    @GetMapping("/credits/anomalies")
    public ApiResponse<Page<Evidence>> anomalies(@RequestParam(required=false) Long activityId,@RequestParam(required=false) String studentNo,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.success(service.anomalies(activityId,studentNo,page,size));}
    @PostMapping("/credits/corrections")
    public ApiResponse<CorrectionResult> correct(@Valid @RequestBody CorrectionRequest request){return ApiResponse.success(service.correct(request));}
}
