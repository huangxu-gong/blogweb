package com.example.blogweb.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** DeepSeek 流式润色：调用 deepseek-chat，按 SSE 逐字回传给前端。 */
@Service
public class DeepSeekService {
    @Value("${deepseek.api-key:}") private String apiKey;
    @Value("${deepseek.base-url:https://api.deepseek.com}") private String baseUrl;
    @Value("${deepseek.model:deepseek-chat}") private String model;

    private final ObjectMapper mapper = new ObjectMapper();

    public boolean configured() {
        return apiKey != null && !apiKey.isBlank() && !apiKey.startsWith("<YOUR_");
    }

    /** 把 style / text 拼成 prompt，并通过 SSE 流式返回。 */
    public void polish(SseEmitter emitter, String style, String text) {
        if (!configured()) {
            sendError(emitter, "DeepSeek API Key 未配置");
            return;
        }
        if (text == null || text.trim().isEmpty()) {
            sendError(emitter, "没有可润色的文本");
            return;
        }

        String systemPrompt = switch (style == null ? "" : style) {
            case "concise" -> "你是一位资深编辑。请把用户给的文本精简压缩，去除冗余和重复表达，保留核心意思。输出纯文本，不要解释。";
            case "expand" -> "你是一位资深写手。请把用户给的文本适当扩写丰富，补充细节让内容更充实。输出纯文本，不要解释。";
            case "formal" -> "你是一位资深编辑。请把用户给的文本改写为正式书面语风格，用词规范严谨。输出纯文本，不要解释。";
            case "casual" -> "你是一位资深写手。请把用户给的文本改写为轻松口语化风格，像朋友聊天一样自然。输出纯文本，不要解释。";
            default -> "你是一位资深编辑。请润色用户给的文本，修正错别字、优化语句通顺度、改善排版节奏，但保持原意不变。输出纯文本，不要解释。";
        };

        Map<String, Object> payload = Map.of(
                "model", model,
                "stream", true,
                "messages", new Object[]{
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", text)
                }
        );

        HttpURLConnection connection = null;
        try {
            byte[] body = mapper.writeValueAsBytes(payload);
            String url = baseUrl.replaceAll("/$", "") + "/chat/completions";
            connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(60000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            connection.setRequestProperty("Authorization", "Bearer " + apiKey);
            connection.setRequestProperty("Accept", "text/event-stream");
            connection.setFixedLengthStreamingMode(body.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(body);
            }

            int status = connection.getResponseCode();
            if (status != 200) {
                String err = readAll(status >= 400 ? connection.getErrorStream() : connection.getInputStream());
                sendError(emitter, "DeepSeek 返回 HTTP " + status + "：" + truncate(err, 200));
                return;
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isEmpty()) continue;
                    if (!line.startsWith("data:")) continue;
                    String data = line.substring(5).trim();
                    if ("[DONE]".equals(data)) break;
                    try {
                        JsonNode node = mapper.readTree(data);
                        JsonNode delta = node.path("choices").path(0).path("delta").path("content");
                        if (delta.isTextual() && !delta.asText().isEmpty()) {
                            emitter.send(SseEmitter.event().name("delta").data(delta.asText()));
                        }
                    } catch (Exception parseErr) {
                        // 跳过无法解析的分片，避免中断整个流
                    }
                }
            }
            emitter.send(SseEmitter.event().name("done").data(""));
            emitter.complete();
        } catch (Exception e) {
            sendError(emitter, "调用 DeepSeek 失败：" + e.getClass().getSimpleName());
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private void sendError(SseEmitter emitter, String message) {
        try {
            emitter.send(SseEmitter.event().name("error").data(message));
        } catch (Exception ignored) { }
        emitter.complete();
    }

    private String readAll(java.io.InputStream stream) {
        if (stream == null) return "";
        try (stream) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }
}
