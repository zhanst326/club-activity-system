package com.campus.club.venue.controller;
import com.campus.club.common.response.ApiResponse;
import com.campus.club.venue.application.VenueService;
import com.campus.club.venue.dto.VenueDtos.*;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api")
public class VenueController {
    private final VenueService service;
    public VenueController(VenueService service){this.service=service;}
    @GetMapping("/venues") public ApiResponse<Page<VenueView>> list(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.success(service.list(page,size));}
    @PostMapping("/venues") public ApiResponse<VenueView> create(@Valid @RequestBody VenueInput in){return ApiResponse.success(service.create(in));}
    @PatchMapping("/venues/{id}") public ApiResponse<VenueView> update(@PathVariable long id,@Valid @RequestBody VenuePatch in){return ApiResponse.success(service.update(id,in));}
    @GetMapping("/venues/{id}/availability") public ApiResponse<Availability> availability(@PathVariable long id,@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime startAt,@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime endAt,@RequestParam int capacity){return ApiResponse.success(service.availability(id,startAt,endAt,capacity));}
    @PostMapping("/bookings") public ApiResponse<BookingView> book(@Valid @RequestBody BookingInput in){return ApiResponse.success(service.request(in));}
    @GetMapping("/bookings/mine") public ApiResponse<List<BookingView>> mine(){return ApiResponse.success(service.mine());}
    @GetMapping("/activities/drafts") public ApiResponse<List<DraftView>> drafts(){return ApiResponse.success(service.drafts());}
}
