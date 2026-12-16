package com.campus.club.participation.controller;
import com.campus.club.participation.application.ParticipationService;
import com.campus.club.participation.dto.ParticipationDtos.*;
import com.campus.club.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
@RestController
@RequestMapping("/api")
public class ParticipationController {
    private final ParticipationService service;
    public ParticipationController(ParticipationService service){this.service=service;}
    @GetMapping("/activities/{id}/participation") public ApiResponse<StudentState> state(@PathVariable long id){return ApiResponse.success(service.studentState(id));}
    @PostMapping("/activities/{id}/registrations") public ApiResponse<StudentState> register(@PathVariable long id){return ApiResponse.success(service.register(id));}
    @PostMapping("/registrations/{id}/cancel") public ApiResponse<StudentState> cancel(@PathVariable long id){return ApiResponse.success(service.cancel(id));}
    @PostMapping("/activities/{id}/checkins") public ApiResponse<StudentState> check(@PathVariable long id,@Valid @RequestBody CheckRequest body){return ApiResponse.success(service.check(id,body.code()));}
    @GetMapping("/registrations/mine") public ApiResponse<Page<Registration>> mine(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.success(service.mine(page,size));}
    @GetMapping("/activities/{id}/registrations") public ApiResponse<Page<Member>> members(@PathVariable long id,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.success(service.members(id,page,size));}
    @GetMapping("/activities/{id}/registrations/export") public ResponseEntity<byte[]> export(@PathVariable long id){return ResponseEntity.ok().contentType(new MediaType("text","csv",StandardCharsets.UTF_8)).header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=registrations-"+id+".csv").body(service.csv(id).getBytes(StandardCharsets.UTF_8));}
    @PostMapping("/activities/{id}/quota-requests") public ApiResponse<Quota> quota(@PathVariable long id,@Valid @RequestBody QuotaInput body){return ApiResponse.success(service.requestQuota(id,body.newCapacity()));}
    @GetMapping("/quota-requests/mine") public ApiResponse<Page<Quota>> myQuotas(@RequestParam(required=false) String status,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.success(service.quotas(false,status,page,size));}
    @GetMapping("/quota-requests") public ApiResponse<Page<Quota>> quotas(@RequestParam(required=false) String status,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.success(service.quotas(true,status,page,size));}
    @PostMapping("/quota-requests/{id}/decision") public ApiResponse<Quota> decision(@PathVariable long id,@Valid @RequestBody Decision body){return ApiResponse.success(service.decide(id,body));}
    @GetMapping("/activities/{id}/checkin-summary") public ApiResponse<Summary> summary(@PathVariable long id){return ApiResponse.success(service.summary(id));}
    @PostMapping("/activities/{id}/close") public ApiResponse<Summary> close(@PathVariable long id){return ApiResponse.success(service.close(id));}
}
