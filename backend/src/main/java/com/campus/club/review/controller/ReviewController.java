package com.campus.club.review.controller;

import com.campus.club.common.response.ApiResponse;
import com.campus.club.review.application.ReviewService;
import com.campus.club.review.dto.ReviewDtos.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ReviewController {
    private final ReviewService service;
    public ReviewController(ReviewService service){this.service=service;}
    @GetMapping("/review-activities")
    public ApiResponse<Page<ActivityOption>> activities(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.success(service.activities(page,size));}
    @GetMapping("/activities/{id}/reviews/mine")
    public ApiResponse<OwnReview> own(@PathVariable long id){return ApiResponse.success(service.own(id));}
    @PostMapping("/activities/{id}/reviews")
    public ApiResponse<Submitted> submit(@PathVariable long id,@Valid @RequestBody SubmitRequest request){return ApiResponse.success(service.submit(id,request));}
    @GetMapping("/activities/{id}/reviews")
    public ApiResponse<Feedback> feedback(@PathVariable long id,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.success(service.feedback(id,page,size));}
    @PatchMapping("/reviews/{id}/visibility")
    public ApiResponse<VisibilityResult> hide(@PathVariable long id,@Valid @RequestBody VisibilityRequest request){return ApiResponse.success(service.hide(id,request));}
}
