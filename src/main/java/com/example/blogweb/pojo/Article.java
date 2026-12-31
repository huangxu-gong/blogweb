package com.example.blogweb.pojo;
import com.baomidou.mybatisplus.annotation.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
@NoArgsConstructor
@AllArgsConstructor
@Data
@TableName("article")
public class Article {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String title;           // 文章标题
    private String content;         // 文章内容
    private String summary;         // 文章摘要
    private Long userId;            // 作者ID
    private Integer viewCount;      // 浏览量
    private Integer status;         // 状态：1-发布  0-草稿
    private String wechatStatus;    // 公众号同步状态：pending/success/failed
    private String wechatMessage;   // 公众号同步结果描述
    private String original;        // 原创声明状态：未声明/已声明
    private String appreciation;    // 赞赏状态：未开启/已开启
    private Integer openComment;    // 留言开关：0-不开启 1-开启
    private String collectionName;  // 合集名称
    private String sourceUrl;       // 原文链接
    private String creationSource;  // 创作来源
    private Integer platformRecommend; // 平台推荐：0-关闭 1-开启
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
    // 非数据库字段，用于显示作者昵称
    @TableField(exist = false)
    private String authorName;
}
