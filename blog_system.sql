/*
Navicat MySQL Data Transfer

Source Server         : localhost_3306
Source Server Version : 80042
Source Host           : localhost:3306
Source Database       : blog_system

Target Server Type    : MYSQL
Target Server Version : 80042
File Encoding         : 65001

Date: 2026-09-12 11:01:40
*/

SET FOREIGN_KEY_CHECKS=0;

-- ----------------------------
-- Table structure for article
-- ----------------------------
DROP TABLE IF EXISTS `article`;
CREATE TABLE `article` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标题',
  `content` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '文章正文内容',
  `summary` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '文章摘要（简介）',
  `user_id` bigint NOT NULL,
  `view_count` int DEFAULT '0' COMMENT '浏览次数（阅读量）',
  `status` tinyint DEFAULT '1' COMMENT '1-发布 0-草稿',
  `wechat_status` varchar(20) DEFAULT NULL COMMENT '公众号同步状态 pending/success/failed',
  `wechat_message` varchar(500) DEFAULT NULL COMMENT '公众号同步结果描述',
  `original` varchar(20) DEFAULT '未声明' COMMENT '原创状态',
  `appreciation` varchar(20) DEFAULT '未开启' COMMENT '赞赏状态',
  `open_comment` tinyint DEFAULT '0' COMMENT '留言开关 0-不开启 1-开启',
  `collection_name` varchar(100) DEFAULT NULL COMMENT '合集名称',
  `source_url` varchar(500) DEFAULT NULL COMMENT '原文链接',
  `creation_source` varchar(100) DEFAULT NULL COMMENT '创作来源',
  `platform_recommend` tinyint DEFAULT '1' COMMENT '平台推荐 0-关闭 1-开启',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=14 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ----------------------------
-- Records of article
-- ----------------------------
INSERT INTO `article` VALUES ('1', '我的第一篇博客（已修改）', '这是修改后的文章内容。', '这是修改后的文章内容。', '1', '13', '1', '2026-09-06 12:13:55', '2026-09-06 12:13:55');
INSERT INTO `article` VALUES ('3', '标题123', '12345678', '12345678', '2', '11', '1', '2026-09-07 15:25:21', '2026-09-07 15:25:21');
INSERT INTO `article` VALUES ('4', '星期一', '分页测试', '分页测试', '2', '5', '0', '2026-09-07 15:49:17', '2026-09-07 15:49:17');
INSERT INTO `article` VALUES ('6', '星期一', '11111111', '11111111', '2', '6', '1', '2026-09-07 15:50:33', '2026-09-07 15:50:33');
INSERT INTO `article` VALUES ('7', '星期一', '测试', '测试', '2', '5', '1', '2026-09-07 15:50:49', '2026-09-07 15:50:49');
INSERT INTO `article` VALUES ('8', '星期一2', '222222', '222222', '2', '13', '1', '2026-09-07 15:51:01', '2026-09-07 15:51:01');
INSERT INTO `article` VALUES ('10', '图片', '![3c94338d-14ed-4552-891c-3eda89737d6c](/uploads/07bffefe-594c-42a9-92c8-6212507bc125.webp)\n风景图片', '上传图片测试', '2', '26', '1', '2026-09-07 17:01:20', '2026-09-07 17:01:20');

-- ----------------------------
-- Table structure for banner
-- ----------------------------
DROP TABLE IF EXISTS `banner`;
CREATE TABLE `banner` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(200) DEFAULT NULL,
  `image_url` varchar(255) NOT NULL,
  `article_id` bigint NOT NULL,
  `sort` int DEFAULT '0' COMMENT '越小越靠前',
  `status` tinyint DEFAULT '1' COMMENT '1-显示 0-隐藏',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ----------------------------
-- Records of banner
-- ----------------------------
INSERT INTO `banner` VALUES ('1', '11', '/uploads/c51d6f93-daba-477d-8174-b10d302521e2.webp', '9', '0', '1', '2026-09-07 21:03:20', '2026-09-07 21:03:20');
INSERT INTO `banner` VALUES ('2', '222', '/uploads/d76d970b-5ba8-4796-9220-9ae20c5e9395.png', '6', '1', '1', '2026-09-07 21:03:37', '2026-09-07 21:03:37');
INSERT INTO `banner` VALUES ('3', '我的第一篇博客（已修改）', '/uploads/b779b061-bfc4-4bda-9bb3-45a78a5b1e76.jpg', '1', '2', '1', '2026-09-08 10:01:21', '2026-09-08 10:01:21');
INSERT INTO `banner` VALUES ('4', '标题123', '/uploads/def1b0c2-e6ce-4968-9703-dc08261e2d4e.jpg', '3', '0', '1', '2026-09-08 10:01:59', '2026-09-08 10:01:59');

-- ----------------------------
-- Table structure for comment
-- ----------------------------
DROP TABLE IF EXISTS `comment`;
CREATE TABLE `comment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `article_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `content` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `status` tinyint DEFAULT '1' COMMENT '1-显示 0-隐藏',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_article_id` (`article_id`)
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ----------------------------
-- Records of comment
-- ----------------------------
INSERT INTO `comment` VALUES ('2', '9', '2', '1', '1', '2026-09-07 17:48:51', '2026-09-07 17:48:51');
INSERT INTO `comment` VALUES ('3', '10', '2', '1', '1', '2026-09-07 17:50:59', '2026-09-07 17:50:59');
INSERT INTO `comment` VALUES ('4', '9', '2', '![1688025012523974](/uploads/5a2fc34b-d802-4211-ad08-f13aa9247ff6.png)', '1', '2026-09-07 18:02:37', '2026-09-07 18:02:37');

-- ----------------------------
-- Table structure for user
-- ----------------------------
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(50) NOT NULL,
  `password` varchar(100) NOT NULL,
  `nickname` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '用户昵称',
  `email` varchar(100) DEFAULT NULL,
  `avatar` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '头像地址',
  `role` tinyint DEFAULT '0' COMMENT '0-普通用户 1-管理员',
  `status` tinyint DEFAULT '1' COMMENT '1-正常 0-禁用',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ----------------------------
-- Records of user
-- ----------------------------
INSERT INTO `user` VALUES ('1', 'testuser', '$2a$10$Jv1J0w7/BaOUFgIGm1bLI.nEMzie2AFlxtoeo91XZBc2QUR6MbA3C', 'testuser', 'test@example.com', '/uploads/f8f1463b-1ec2-4e88-82bc-a84007d0ff49.webp', '1', '1', '2026-09-06 11:17:44', '2026-09-08 10:02:43');
INSERT INTO `user` VALUES ('2', 'admin', '$2a$10$HkMjG28PbgiXMATRGvUkoOLJeVg9P1rSFnQUumU6SyL149G9iG7nC', 'admin', null, null, '0', '1', '2026-09-07 15:20:23', '2026-09-07 15:20:23');
INSERT INTO `user` VALUES ('3', 'zhangsan', '$2a$10$xHvdiVwPY.gXO.V1p60X1u4yAqEvy0g7IVRYJUERteHhmu2vYtB/y', 'zhangsan', null, null, '0', '1', '2026-09-10 18:05:21', '2026-09-10 18:05:21');
