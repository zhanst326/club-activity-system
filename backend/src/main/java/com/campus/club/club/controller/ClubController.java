package com.campus.club.club.controller;

import com.campus.club.club.application.ClubService;
import com.campus.club.club.dto.ClubDtos.*;
import com.campus.club.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ClubController {
    private final ClubService clubs;
    public ClubController(ClubService clubs) { this.clubs=clubs; }
    @PostMapping("/clubs")
    public ApiResponse<Submission> register(@Valid @RequestBody RegisterRequest input) { return ApiResponse.success(clubs.register(input)); }
    @PatchMapping("/clubs/{id}")
    public ApiResponse<ClubView> update(@PathVariable long id,@Valid @RequestBody UpdateRequest input) { return ApiResponse.success(clubs.update(id,input)); }
    @PostMapping("/clubs/{id}/annual-reviews")
    public ApiResponse<Submission> annual(@PathVariable long id,@Valid @RequestBody AnnualRequest input) { return ApiResponse.success(clubs.submitAnnual(id,input)); }
    @PostMapping("/club-reviews/{id}/decision")
    public ApiResponse<DecisionResult> registerDecision(@PathVariable long id,@Valid @RequestBody DecisionRequest input) { return ApiResponse.success(clubs.decide(id,"REGISTER",input)); }
    @PostMapping("/annual-reviews/{id}/decision")
    public ApiResponse<DecisionResult> annualDecision(@PathVariable long id,@Valid @RequestBody DecisionRequest input) { return ApiResponse.success(clubs.decide(id,"ANNUAL",input)); }
    @GetMapping("/clubs")
    public ApiResponse<Page<ClubView>> list(@RequestParam(defaultValue="") String keyword,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int pageSize) { return ApiResponse.success(clubs.publicClubs(keyword,page,pageSize)); }
    @GetMapping("/clubs/{id}")
    public ApiResponse<ClubView> detail(@PathVariable long id) { return ApiResponse.success(clubs.publicDetail(id)); }
    // Supplemental UI endpoints, not new FR/IF identifiers.
    @GetMapping("/clubs/school-year")
    public ApiResponse<Map<String,String>> year() { return ApiResponse.success(Map.of("schoolYear",clubs.currentYear())); }
    @GetMapping("/clubs/mine")
    public ApiResponse<Page<ClubView>> mine(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int pageSize) { return ApiResponse.success(clubs.myClubs(page,pageSize)); }
    @GetMapping("/club-reviews/mine")
    public ApiResponse<Page<ReviewView>> myReviews(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int pageSize) { return ApiResponse.success(clubs.myReviews(page,pageSize)); }
    @GetMapping("/club-reviews")
    public ApiResponse<Page<ReviewView>> adminReviews(@RequestParam(defaultValue="PENDING") String status,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int pageSize) { return ApiResponse.success(clubs.adminReviews(status,page,pageSize)); }
}
