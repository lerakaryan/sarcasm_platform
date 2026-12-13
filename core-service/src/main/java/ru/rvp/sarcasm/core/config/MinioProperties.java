package ru.rvp.sarcasm.core.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.minio")
public record MinioProperties(
        String endpoint,
        String accessKey,
        String secretKey,
        String rawBucket,
        String segmentsBucket,
        Duration presignTtl) {
}
