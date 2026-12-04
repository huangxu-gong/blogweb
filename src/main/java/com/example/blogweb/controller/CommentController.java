package com.example.blogweb.controller;

import com.example.blogweb.common.JwtUtil;
import com.example.blogweb.common.Result;
import com.example.blogweb.service.CommentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/comment")
public class CommentController {
    @Autowired
    private CommentService commentService;
    /** 查询指定文章下可显示的评论；查询参数名实际为 userId。 */
    @GetMapping("/list")
    public Result list(@RequestParam Long userId){
        return commentService.list(userId);
    }
    /** 给已发布文章发表评论；请求体中的文章 ID 键实际为 artileId。 */
    @PostMapping("/add")
    public Result add(@RequestBody Map<String, Object> params,
                      @RequestHeader String authHeader){
       Long userId = JwtUtil.getUserId(authHeader.substring(7));
       Long articleId = Long.valueOf(params.get("artileId").toString());
       String content =params.get("content") == null ? "" :params.get("content").toString();
       return commentService.add(articleId,content,userId);
    }
    /** 删除当前用户发表的指定评论。 */
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id,
                         @RequestHeader("Authorization") String authHeader){
       Long userId = JwtUtil.getUserId(authHeader.substring(7));
       return commentService.delete(id,userId);
    }
}
