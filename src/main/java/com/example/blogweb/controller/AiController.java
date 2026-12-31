package com.example.blogweb.controller;

import com.example.blogweb.service.DeepSeekService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** AI 润色：通过 SSE 把 DeepSeek 流式输出实时推给前端。 */
@RestController
@RequestMapping("/api/ai")
public class AiController {
    @Autowired
    private DeepSeekService deepSeekService;

    private final ExecutorService executor = Executors.newFixedThreadPool(2);

    @PostMapping("/polish")
    public SseEmitter polish(@RequestBody Map<String, String> body) {
        // SSE 连接默认 0 表示无限，AI 调用可能要 30s+，给 60s 兜底
        SseEmitter emitter = new SseEmitter(60000L);
        String style = body.getOrDefault("style", "default");
        String text = body.getOrDefault("text", "");
        executor.submit(() -> deepSeekService.polish(emitter, style, text));
        return emitter;
    }
}
