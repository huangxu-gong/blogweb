package com.example.blogweb.controller;

import com.example.blogweb.common.JwtUtil;
import com.example.blogweb.common.Result;
import com.example.blogweb.pojo.Article;
import com.example.blogweb.service.AdminService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    @Autowired
    private AdminService adminService;

    /** 管理员查询用户列表，返回数据不含密码。 */
    @GetMapping("/users")
    public Result users(@RequestHeader("Authorization") String auth) {
        Long adminId = JwtUtil.getUserId(auth.substring(7));
        return adminService.listUsers(adminId);
    }

    /** 管理员启用或禁用普通用户；不能操作自己或其他管理员。 */
    @PutMapping("/users/status")
    public Result updateStatus(@RequestHeader("Authorization") String auth,
                               @RequestBody Map<String, Object> params) {
        Long adminId = JwtUtil.getUserId(auth.substring(7));
        Long userId = Long.valueOf(params.get("userId").toString());
        Integer status = Integer.valueOf(params.get("status").toString());
        return adminService.updateStatus(adminId, userId, status);
    }
    /** 管理员分页查询全部文章，可按标题或摘要搜索。 */
    @GetMapping("/articles")
    public Result articles(@RequestHeader("Authorization") String auth,
                           @RequestParam(defaultValue = "1") int pageNum,
                           @RequestParam(defaultValue = "10") int pageSize,
                           @RequestParam(required = false) String keyword) {
        Long adminId = JwtUtil.getUserId(auth.substring(7));
        return adminService.articleList(adminId, pageNum, pageSize, keyword);
    }

    /** 管理员查看文章详情，包括草稿。 */
    @GetMapping("/articles/{id}")
    public Result articleDetail(@RequestHeader("Authorization") String auth,
                                @PathVariable Long id) {
        Long adminId = JwtUtil.getUserId(auth.substring(7));
        return adminService.articleDetail(adminId, id);
    }

    /** 管理员修改文章标题、正文、摘要或状态。 */
    @PutMapping("/articles")
    public Result articleUpdate(@RequestHeader("Authorization") String auth,
                                @RequestBody Article article) {
        Long adminId = JwtUtil.getUserId(auth.substring(7));
        return adminService.articleUpdate(adminId, article);
    }

    /** 管理员发布文章或将文章改为草稿。 */
    @PutMapping("/articles/status")
    public Result articleStatus(@RequestHeader("Authorization") String auth,
                                @RequestBody Map<String, Object> params) {
        Long adminId = JwtUtil.getUserId(auth.substring(7));
        Long id = Long.valueOf(params.get("id").toString());
        Integer status = Integer.valueOf(params.get("status").toString());
        return adminService.articleStatus(adminId, id, status);
    }

    /** 管理员按 ID 删除文章。 */
    @DeleteMapping("/articles/{id}")
    public Result articleDelete(@RequestHeader("Authorization") String auth,
                                @PathVariable Long id) {
        Long adminId = JwtUtil.getUserId(auth.substring(7));
        return adminService.articleDelete(adminId, id);
    }
    /** 管理员分页查询全部评论，可按内容搜索。 */
    @GetMapping("/comments")
    public Result comments(@RequestHeader("Authorization") String auth,
                           @RequestParam(defaultValue = "1") int pageNum,
                           @RequestParam(defaultValue = "10") int pageSize,
                           @RequestParam(required = false) String keyword) {
        Long adminId = JwtUtil.getUserId(auth.substring(7));
        return adminService.commentList(adminId, pageNum, pageSize, keyword);
    }

    /** 管理员显示或隐藏评论。 */
    @PutMapping("/comments/status")
    public Result commentStatus(@RequestHeader("Authorization") String auth,
                                @RequestBody Map<String, Object> params) {
        Long adminId = JwtUtil.getUserId(auth.substring(7));
        Long id = Long.valueOf(params.get("id").toString());
        Integer status = Integer.valueOf(params.get("status").toString());
        return adminService.commentStatus(adminId, id, status);
    }

    /** 管理员按 ID 删除评论。 */
    @DeleteMapping("/comments/{id}")
    public Result commentDelete(@RequestHeader("Authorization") String auth,
                                @PathVariable Long id) {
        Long adminId = JwtUtil.getUserId(auth.substring(7));
        return adminService.commentDelete(adminId, id);
    }
}
