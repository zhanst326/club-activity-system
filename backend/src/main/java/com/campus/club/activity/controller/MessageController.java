package com.campus.club.activity.controller;
import com.campus.club.activity.application.MessageService;
import com.campus.club.activity.dto.ActivityDtos.*;
import com.campus.club.common.response.ApiResponse;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/messages")
public class MessageController {
    private final MessageService service;
    public MessageController(MessageService service){this.service=service;}
    @GetMapping public ApiResponse<Page<MessageView>> page(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.success(service.page(page,size));}
    @PatchMapping("/{id}/read") public ApiResponse<Void> read(@PathVariable long id){service.read(id);return ApiResponse.success();}
}
