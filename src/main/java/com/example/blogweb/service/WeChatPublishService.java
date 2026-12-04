package com.example.blogweb.service;

import com.example.blogweb.pojo.Article;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.HtmlUtils;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 将已发布博客文章创建为公众号草稿，再提交公众号发布。 */
@Service
public class WeChatPublishService {
    private static final String API = "https://api.weixin.qq.com/cgi-bin/";
    private static final String DEFAULT_COVER_FILE = "d76d970b-5ba8-4796-9220-9ae20c5e9395.png";
    private static final Pattern GALLERY = Pattern.compile("<!-- GAL:(\\[.*?]) -->", Pattern.DOTALL);
    private static final Pattern LOCAL_IMAGE = Pattern.compile("/uploads/([a-zA-Z0-9._-]+\\.(?:jpg|jpeg|png|gif|webp))", Pattern.CASE_INSENSITIVE);
    // 公众号正文会忽略博客的 CSS，只认内联样式，这里统一图文排版。
    private static final String WRAP_STYLE = "font-size:16px;line-height:1.75;color:#3f3f3f;letter-spacing:.5px;word-break:break-word;";
    private static final String PARAGRAPH_STYLE = "margin:0 0 18px;line-height:1.75;text-align:justify;";
    private static final String IMAGE_STYLE = "display:block;max-width:100%;height:auto;margin:24px auto;border-radius:8px;";
    private final RestClient client = RestClient.builder()
            .defaultHeader("User-Agent", "Mozilla/5.0")
            .defaultHeader("Accept", "*/*")
            .build();
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${wechat.app-id:}") private String appId;
    @Value("${wechat.app-secret:}") private String appSecret;
    @Value("${wechat.cover-image-path:}") private String coverImagePath;
    @Value("${file.upload-path}") private String uploadPath;

    public boolean configured() {
        return !appId.isBlank() && !appSecret.isBlank();
    }

    /** 返回同步结果；失败时保留博客已发布的文章并明确提示原因。 */
    public String publish(Article article) {
        if (!configured()) return "公众号未配置，文章仅发布在博客";
        String stage = "获取公众号接口凭证";
        try {
            String token = token();
            Path cover = coverFor(article.getContent());
            if (cover == null) return "公众号同步失败：请在文章中插入 JPG/PNG 图片，或配置 WECHAT_COVER_IMAGE_PATH";
            stage = "上传封面素材";
            String thumbId = uploadFile("material/add_material", token, cover, true).path("media_id").asText();
            if (thumbId.isBlank()) return "公众号同步失败：封面素材上传未返回 media_id";
            stage = "处理正文及上传正文图片";
            String html = contentHtml(article.getContent(), token);
            Map<String, Object> news = Map.of(
                    "articles", List.of(Map.of(
                            "title", article.getTitle(),
                    "digest", article.getSummary() == null ? "" : article.getSummary().substring(0, Math.min(120, article.getSummary().length())),
                            "content", html,
                            "thumb_media_id", thumbId,
                            "need_open_comment", 0
                    ))
            );
            stage = "创建公众号草稿";
            String draftId = postJson("draft/add", token, news).path("media_id").asText();
            if (draftId.isBlank()) return "公众号同步失败：草稿接口未返回 media_id";
            stage = "提交公众号发布";
            JsonNode published;
            try {
                published = postJson("freepublish/submit", token, Map.of("media_id", draftId));
            } catch (IllegalStateException submitError) {
                String message = submitError.getMessage() == null ? "发布接口调用失败" : submitError.getMessage();
                if (message.contains("48001")) {
                    return "文章已同步到公众号草稿箱（草稿 ID：" + draftId
                            + "），但该公众号未授权自动发布接口（48001）；请在公众号后台草稿箱手动发布";
                }
                return "文章已同步到公众号草稿箱（草稿 ID：" + draftId + "），自动发布失败：" + message;
            }
            String publishId = published.path("publish_id").asText();
            if (publishId.isBlank()) return "公众号已接收请求，但没有返回发布任务 ID，请检查公众号后台";
            try {
                stage = "查询公众号发布状态";
                JsonNode status = postJson("freepublish/get", token, Map.of("publish_id", publishId));
                int publishStatus = status.path("publish_status").asInt(-1);
                if (publishStatus == 0) return "公众号文章已发布，公众号文章 ID：" + status.path("article_id").asText();
                if (publishStatus == 1) return "公众号已接收发布任务，当前仍在处理中；任务 ID：" + publishId;
                if (publishStatus == 2 || publishStatus == 3) {
                    return "公众号发布失败（状态 " + publishStatus + "），任务 ID：" + publishId;
                }
                return "公众号已接收发布任务，暂时无法确认最终状态；任务 ID：" + publishId;
            } catch (Exception statusError) {
                return "公众号已接收发布任务，但状态查询失败；任务 ID：" + publishId + "。请到公众号后台查看发布记录";
            }
        } catch (Exception e) {
            // HTTP 客户端异常可能含请求 URL，URL 中有密钥，不能回传或记录原始异常消息。
            if (e instanceof RestClientResponseException responseError) {
                try {
                    JsonNode errorBody = mapper.readTree(responseError.getResponseBodyAsString());
                    if (errorBody.has("errcode") || errorBody.has("errmsg")) {
                        String code = errorBody.has("errcode") ? String.valueOf(errorBody.path("errcode").asInt()) : "未知";
                        String message = errorBody.path("errmsg").asText("公众号接口拒绝请求");
                        return "公众号同步失败：" + stage + "（微信 " + code + "）：" + message.replace(appSecret, "[已隐藏]");
                    }
                } catch (Exception ignored) { }
                String detail = responseError.getResponseBodyAsString()
                        .replace(appSecret, "[hidden]")
                        .replaceAll("(?i)(access_token\\s*[=:]\\s*)[^&\\s\\\"']+", "$1[hidden]")
                        .replaceAll("[\\r\\n\\t]+", " ").trim();
                if (detail.length() > 300) detail = detail.substring(0, 300);
                return "公众号同步失败：" + stage + "（微信 HTTP " + responseError.getStatusCode().value()
                        + (detail.isBlank() ? "" : "）：" + detail) + (detail.isBlank() ? "）" : "");
            }
            if (e instanceof IllegalStateException && e.getMessage() != null && !e.getMessage().contains(appSecret)) {
                return "公众号同步失败：" + stage + "：" + e.getMessage();
            }
            return "公众号同步失败：" + stage + "；请检查接口权限、配置和网络";
        }
    }

    private String token() {
        JsonNode result = checked(client.get().uri(API + "token?grant_type=client_credential&appid={id}&secret={secret}", appId, appSecret)
                .retrieve().body(JsonNode.class));
        String token = result.path("access_token").asText();
        if (token.isBlank()) throw new IllegalStateException("未取得 access_token");
        return token;
    }

    private JsonNode checked(JsonNode result) {
        if (result == null) throw new IllegalStateException("公众号接口未返回数据");
        int code = result.path("errcode").asInt(0);
        if (code != 0) throw new IllegalStateException("公众号接口错误 " + code + "：" + result.path("errmsg").asText());
        return result;
    }

    private JsonNode postJson(String endpoint, String token, Object payload) {
        HttpURLConnection connection = null;
        try {
            byte[] body = mapper.writeValueAsBytes(payload);
            String url = API + endpoint + "?access_token=" + token;
            connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(20000);
            connection.setDoOutput(true);
            connection.setRequestProperty("User-Agent", "Mozilla/5.0");
            connection.setRequestProperty("Accept", "*/*");
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            connection.setFixedLengthStreamingMode(body.length);
            try (var output = connection.getOutputStream()) {
                output.write(body);
            }
            int status = connection.getResponseCode();
            InputStream response = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String responseText = "";
            if (response != null) {
                try (response) { responseText = new String(response.readAllBytes(), StandardCharsets.UTF_8); }
            }
            JsonNode result = responseText.isBlank() ? null : mapper.readTree(responseText);
            if (status >= 400) {
                if (result != null && (result.has("errcode") || result.has("errmsg"))) {
                    throw new IllegalStateException("公众号接口错误 " + result.path("errcode").asInt()
                            + "：" + result.path("errmsg").asText("请求被拒绝"));
                }
                throw new IllegalStateException("公众号接口 HTTP " + status);
            }
            return checked(result);
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("公众号接口请求失败（" + e.getClass().getSimpleName() + "）");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private Path coverFor(String content) {
        if (coverImagePath != null && !coverImagePath.isBlank()) {
            Path configured = Path.of(coverImagePath).toAbsolutePath().normalize();
            if (Files.isRegularFile(configured)) return configured;
        }
        Matcher matcher = LOCAL_IMAGE.matcher(content == null ? "" : content);
        while (matcher.find()) {
            Path file = localFile(matcher.group(1));
            if (file != null && matcher.group(1).matches("(?i).*\\.(jpg|jpeg|png)")) return file;
        }
        // The repository ships with this landscape PNG so text-only posts still have a usable cover.
        return localFile(DEFAULT_COVER_FILE);
    }

    private Path localFile(String filename) {
        Path dir = Path.of(uploadPath).toAbsolutePath().normalize();
        Path file = dir.resolve(filename).normalize();
        return file.startsWith(dir) && Files.isRegularFile(file) ? file : null;
    }

    private JsonNode uploadFile(String endpoint, String token, Path file, boolean cover) {
        String boundary = "----BlogUpload" + java.util.UUID.randomUUID().toString().replace("-", "");
        String filename = file.getFileName().toString();
        String fileType;
        try {
            fileType = Files.probeContentType(file);
        } catch (Exception e) {
            fileType = null;
        }
        if (fileType == null) fileType = "application/octet-stream";
        byte[] prefix = ("--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"media\"; filename=\"" + filename + "\"\r\n"
                + "Content-Type: " + fileType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] suffix = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
        try {
            byte[] fileBytes = Files.readAllBytes(file);
            ByteArrayOutputStream body = new ByteArrayOutputStream(prefix.length + fileBytes.length + suffix.length);
            body.write(prefix);
            body.write(fileBytes);
            body.write(suffix);

            String url = API + endpoint + "?access_token=" + token + (cover ? "&type=thumb" : "");
            HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(20000);
            connection.setDoOutput(true);
            connection.setRequestProperty("User-Agent", "Mozilla/5.0");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            connection.setFixedLengthStreamingMode(body.size());
            try (var output = connection.getOutputStream()) {
                output.write(body.toByteArray());
            }

            int status = connection.getResponseCode();
            InputStream response = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String responseText = "";
            if (response != null) {
                try (response) { responseText = new String(response.readAllBytes(), StandardCharsets.UTF_8); }
            }
            if (status >= 400) {
                throw new IllegalStateException("公众号素材上传 HTTP " + status
                        + (responseText.isBlank() ? "" : "：" + responseText));
            }
            return checked(mapper.readTree(responseText));
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("公众号素材上传请求失败（" + e.getClass().getSimpleName() + "）");
        }
    }

    private String contentHtml(String content, String token) throws Exception {
        String raw = content == null ? "" : content;
        Matcher gallery = GALLERY.matcher(raw);
        List<String> galleryImages = new ArrayList<>();
        if (gallery.find()) {
            JsonNode urls = mapper.readTree(gallery.group(1));
            if (urls.isArray()) urls.forEach(url -> galleryImages.add(url.asText()));
            raw = gallery.replaceFirst("");
        }
        String html = raw.startsWith("<!-- RICH -->") ? raw.substring("<!-- RICH -->".length())
                : "<p>" + HtmlUtils.htmlEscape(raw).replace("\n", "<br>") + "</p>";
        for (String url : galleryImages) html += "<p><img src=\"" + HtmlUtils.htmlEscape(url) + "\"></p>";
        Matcher images = LOCAL_IMAGE.matcher(html);
        StringBuffer output = new StringBuffer();
        while (images.find()) {
            Path file = localFile(images.group(1));
            if (file == null) throw new IllegalStateException("正文图片文件不存在：" + images.group(1));
            String wechatUrl = uploadFile("media/uploadimg", token, file, false).path("url").asText();
            if (wechatUrl.isBlank()) throw new IllegalStateException("正文图片上传未返回地址");
            images.appendReplacement(output, Matcher.quoteReplacement(wechatUrl));
        }
        images.appendTail(output);
        return weChatHtml(output.toString());
    }

    /** 把博客富文本转换成公众号可识别的内联样式，保证图文间距和层级一致。 */
    private String weChatHtml(String html) {
        String body = html.replaceAll("(?i)\\sstyle\\s*=\\s*\"[^\"]*\"", "")
                .replaceAll("(?i)\\sstyle\\s*=\\s*'[^']*'", "");
        // 单独成段的图片由图片自身外边距控制间距，避免段落与图片外边距叠加。
        body = body.replaceAll("(?is)<p(?:\\s[^>]*)?>\\s*(<img[^>]*?/?>)\\s*</p>",
                "<p style=\"margin:0;text-align:center;\">$1</p>");
        body = body.replaceAll("(?i)<img([^>]*?)/?>", "<img$1 style=\"" + IMAGE_STYLE + "\">");
        body = body.replaceAll("(?i)<p(?![^>]*\\bstyle\\s*=)(?:\\s[^>]*)?>", "<p style=\"" + PARAGRAPH_STYLE + "\">");
        body = body.replaceAll("(?i)<div(?:\\s[^>]*)?>", "<div style=\"" + PARAGRAPH_STYLE + "\">");
        body = body.replaceAll("(?i)<h2(?:\\s[^>]*)?>",
                "<h2 style=\"margin:30px 0 16px;padding-left:10px;border-left:4px solid #6d4aff;font-size:20px;font-weight:700;line-height:1.45;color:#1d1e36;\">");
        body = body.replaceAll("(?i)<h3(?:\\s[^>]*)?>",
                "<h3 style=\"margin:24px 0 12px;font-size:18px;font-weight:700;line-height:1.5;color:#1d1e36;\">");
        body = body.replaceAll("(?i)<blockquote(?:\\s[^>]*)?>",
                "<blockquote style=\"margin:20px 0;padding:12px 16px;background:#f6f5ff;border-left:4px solid #c9c2ff;border-radius:0 6px 6px 0;color:#5a5c78;font-size:15px;line-height:1.75;\">");
        body = body.replaceAll("(?i)<ul(?:\\s[^>]*)?>", "<ul style=\"margin:0 0 18px;padding-left:22px;list-style:disc;\">");
        body = body.replaceAll("(?i)<ol(?:\\s[^>]*)?>", "<ol style=\"margin:0 0 18px;padding-left:22px;list-style:decimal;\">");
        body = body.replaceAll("(?i)<li(?:\\s[^>]*)?>", "<li style=\"margin:8px 0;line-height:1.75;\">");
        body = body.replaceAll("(?i)<strong(?:\\s[^>]*)?>", "<strong style=\"font-weight:700;color:#1d1e36;\">");
        body = body.replaceAll("(?i)<b(?:\\s[^>]*)?>", "<b style=\"font-weight:700;color:#1d1e36;\">");
        body = body.replaceAll("(?i)<a\\s", "<a style=\"color:#576b95;text-decoration:none;word-break:break-all;\" ");
        return "<section style=\"" + WRAP_STYLE + "\">" + body + "</section>";
    }
}
