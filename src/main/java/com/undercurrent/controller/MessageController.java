package com.undercurrent.controller;

import com.undercurrent.common.ApiResponse;
import com.undercurrent.dto.OpenConversationRequest;
import com.undercurrent.dto.SendMessageRequest;
import com.undercurrent.service.MessageService;
import com.undercurrent.vo.ConversationVO;
import com.undercurrent.vo.DirectMessageVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    @GetMapping("/conversations")
    public ApiResponse<List<ConversationVO>> conversations(
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(messageService.listConversations(userId));
    }

    @PostMapping("/conversations")
    public ApiResponse<ConversationVO> openConversation(
            @RequestBody OpenConversationRequest req,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(messageService.openConversation(userId, req));
    }

    @GetMapping("/conversations/{id}/messages")
    public ApiResponse<List<DirectMessageVO>> messages(
            @PathVariable Long id,
            @RequestParam(required = false) Long afterId,
            @RequestParam(required = false) Long beforeId,
            @RequestParam(defaultValue = "50") int limit,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(messageService.listMessages(userId, id, afterId, beforeId, limit));
    }

    @PostMapping("/conversations/{id}/messages")
    public ApiResponse<DirectMessageVO> send(
            @PathVariable Long id,
            @Valid @RequestBody SendMessageRequest req,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(messageService.sendMessage(userId, id, req));
    }

    @PostMapping("/conversations/{id}/read")
    public ApiResponse<Map<String, Object>> markRead(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        int changed = messageService.markRead(userId, id);
        return ApiResponse.ok(Map.of("ok", true, "changed", changed));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Object>> unreadCount(
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(Map.of("count", messageService.unreadCount(userId)));
    }
}
