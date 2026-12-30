package com.undercurrent.controller;

import com.undercurrent.common.ApiResponse;
import com.undercurrent.common.PageResult;
import com.undercurrent.dto.CreatePostRequest;
import com.undercurrent.dto.CreateReplyRequest;
import com.undercurrent.service.PostService;
import com.undercurrent.vo.PostVO;
import com.undercurrent.vo.ReplyVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    /**
     * 讨论列表
     * GET /api/posts?channel=作品反馈&keyword=&tag=&page=1&size=20
     * 「全部」或省略 channel 表示不按频道过滤
     */
    @GetMapping
    public ApiResponse<PageResult<PostVO>> list(
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String entryType,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) Long author,
            @RequestParam(required = false, defaultValue = "false") boolean following,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(postService.list(channel, entryType, keyword, tag, author, userId,
                following, normPage(page), normSize(size)));
    }

    /**
     * 引用选择器候选：tab = saved(收藏) / liked(点赞) / mine(我的帖子)
     * GET /api/posts/candidates?tab=saved&limit=50
     */
    @GetMapping("/candidates")
    public ApiResponse<java.util.List<PostVO>> candidates(
            @RequestParam(defaultValue = "saved") String tab,
            @RequestParam(defaultValue = "50") int limit,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(postService.candidates(tab, userId, limit));
    }

    @GetMapping("/{id}")
    public ApiResponse<PostVO> detail(@PathVariable Long id,
                                        @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(postService.detail(id, userId));
    }

    @PostMapping
    public ApiResponse<PostVO> create(@Valid @RequestBody CreatePostRequest req,
                                        @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(postService.create(req, userId));
    }

    @PutMapping("/{id}")
    public ApiResponse<PostVO> update(@PathVariable Long id,
                                      @RequestBody CreatePostRequest req,
                                      @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(postService.update(id, req, userId));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id,
                                    @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        postService.delete(id, userId);
        return ApiResponse.ok(null);
    }

    /** 发表回复 */
    @PostMapping("/{id}/replies")
    public ApiResponse<ReplyVO> reply(@PathVariable Long id,
                                      @Valid @RequestBody CreateReplyRequest req,
                                      @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(postService.reply(id, req, userId));
    }

    /** 点赞 / 取消点赞回复 */
    @PostMapping("/{id}/replies/{replyId}/like")
    public ApiResponse<Map<String, Object>> likeReply(@PathVariable Long id,
                                                      @PathVariable Long replyId,
                                                      @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(postService.toggleReplyLike(id, replyId, userId));
    }

    /** 删除回复（仅作者） */
    @DeleteMapping("/{id}/replies/{replyId}")
    public ApiResponse<Void> deleteReply(@PathVariable Long id,
                                         @PathVariable Long replyId,
                                         @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        postService.deleteReply(id, replyId, userId);
        return ApiResponse.ok(null);
    }

    /** 点赞 / 取消点赞 */
    @PostMapping("/{id}/like")
    public ApiResponse<Map<String, Object>> like(@PathVariable Long id,
                                                 @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(postService.toggleLike(id, userId));
    }

    /** 收藏 / 取消收藏 */
    @PostMapping("/{id}/save")
    public ApiResponse<Map<String, Object>> save(@PathVariable Long id,
                                                 @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(postService.toggleSave(id, userId));
    }

    /** 限制 / 取消限制（降低该条内容投放权重） */
    @PostMapping("/{id}/restrict")
    public ApiResponse<Map<String, Object>> restrict(@PathVariable Long id,
                                                     @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(postService.toggleRestrict(id, userId));
    }

    private int normPage(int page) { return Math.max(1, page); }

    private int normSize(int size) { return Math.min(100, Math.max(1, size)); }
}
