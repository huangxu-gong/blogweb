package com.example.blogweb.controller;
import com.example.blogweb.common.Result;
import com.example.blogweb.pojo.Banner;
import com.example.blogweb.service.BannerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/banner")
public class BannerController {

    @Autowired
    private BannerService bannerService;

    /** 公开查询首页可显示的轮播图，按 sort 升序排列。 */
    @GetMapping("/list")
    public Result list() {
        return bannerService.list();
    }

    /** 管理员查询全部轮播图，包括隐藏项。 */
    @GetMapping("/all")
    public Result all() {
        return bannerService.all();
    }

    /** 管理员新增指向已发布文章的轮播图。 */
    @PostMapping("/add")
    public Result add(@RequestBody Banner banner) {
        return bannerService.add(banner);
    }

    /** 管理员按 ID 删除轮播图。 */
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id) {
        return bannerService.delete(id);
    }
}
