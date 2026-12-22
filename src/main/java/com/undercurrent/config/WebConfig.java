package com.undercurrent.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 允许前端本地（4173 / 5173 等端口）直接调用，省得开发期反复配代理。
 * 上线时把 allowedOriginPatterns 收窄到正式域名。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    /** 用户头像放在外置目录，重启/clean 都不丢，也不污染 classpath */
    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String dir = uploadDir.endsWith("/") ? uploadDir : uploadDir + "/";
        registry.addResourceHandler("/avatars/**")
                .addResourceLocations("file:" + dir + "avatars/", "classpath:/static/avatars/");
        registry.addResourceHandler("/post-images/**")
                .addResourceLocations("file:" + dir + "post-images/", "classpath:/static/post-images/");
        registry.addResourceHandler("/post-videos/**")
                .addResourceLocations("file:" + dir + "post-videos/");
        registry.addResourceHandler("/stickers/**")
                .addResourceLocations("file:" + dir + "stickers/");
        registry.addResourceHandler("/plugin-covers/**")
                .addResourceLocations("file:" + dir + "plugin-covers/");
        registry.addResourceHandler("/plugin-files/**")
                .addResourceLocations("file:" + dir + "plugin-files/");
        registry.addResourceHandler("/track-covers/**")
                .addResourceLocations("file:" + dir + "track-covers/");
        registry.addResourceHandler("/track-audio/**")
                .addResourceLocations("file:" + dir + "track-audio/");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns("http://localhost:*", "http://127.0.0.1:*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
        // 允许前端 Web Audio fetch 音频做真实波形峰值提取（否则仅 <audio> 可播，fetch 被 CORS 拦）
        registry.addMapping("/track-audio/**")
                .allowedOriginPatterns("http://localhost:*", "http://127.0.0.1:*")
                .allowedMethods("GET", "HEAD", "OPTIONS")
                .allowedHeaders("*")
                .maxAge(3600);
    }
}
