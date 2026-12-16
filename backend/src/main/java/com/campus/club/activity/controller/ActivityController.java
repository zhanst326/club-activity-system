package com.campus.club.activity.controller;
import com.campus.club.activity.application.ActivityService;
import com.campus.club.activity.dto.ActivityDtos.*;
import com.campus.club.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
@RestController
@RequestMapping("/api/activities")
public class ActivityController {
    private final ActivityService service;
    public ActivityController(ActivityService service){this.service=service;}
    @PatchMapping("/{id}/draft") public ApiResponse<Transition> edit(@PathVariable long id,@Valid @RequestBody ActivityInput in){return ApiResponse.success(service.edit(id,in));}
    @PostMapping("/{id}/submit") public ApiResponse<Transition> submit(@PathVariable long id,@Valid @RequestBody ActivityInput in){return ApiResponse.success(service.submit(id,in));}
    @PostMapping("/{id}/decision") public ApiResponse<Transition> decide(@PathVariable long id,@Valid @RequestBody Decision in){return ApiResponse.success(service.decide(id,in));}
    @PostMapping("/{id}/cancel") public ApiResponse<Transition> cancel(@PathVariable long id){return ApiResponse.success(service.cancel(id));}
    @GetMapping public ApiResponse<Page<ActivityView>> browse(@RequestParam(required=false) String type,@RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate date,@RequestParam(required=false) Long clubId,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.success(service.browse(type,date,clubId,page,size));}
    @GetMapping("/mine") public ApiResponse<Page<ActivityView>> mine(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.success(service.mine(page,size));}
    @GetMapping("/admin") public ApiResponse<Page<ActivityView>> admin(@RequestParam(required=false) String status,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.success(service.admin(status,page,size));}
    @GetMapping("/{id}") public ApiResponse<ActivityView> detail(@PathVariable long id){return ApiResponse.success(service.detail(id));}
    @GetMapping("/{id}/share-link") public ApiResponse<ShareLink> share(@PathVariable long id){return ApiResponse.success(service.share(id));}
    @GetMapping("/{id}/check-code") public ResponseEntity<ApiResponse<CheckCode>> checkCode(@PathVariable long id){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(service.checkCode(id)));}
}
