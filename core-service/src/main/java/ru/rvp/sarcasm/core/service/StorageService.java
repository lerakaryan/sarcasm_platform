package ru.rvp.sarcasm.core.service;

import java.util.concurrent.TimeUnit;

import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.http.Method;
import org.springframework.stereotype.Service;

import ru.rvp.sarcasm.core.config.MinioProperties;

/**
 * S3 Presigned URLs: браузер асессора качает аудио напрямую из MinIO,
 * минуя Java-сервис.
 *
 * ГРАБЛИ: SDK подписывает ссылку под тот host, который видит сам. В Docker это
 * http://minio:9000 — браузер такой адрес не резолвит. Лечится MINIO_SERVER_URL
 * в compose (см. infra/docker-compose.yml).
 */
@Service
public class StorageService {

    private final MinioClient minio;
    private final MinioProperties props;

    public StorageService(MinioClient minio, MinioProperties props) {
        this.minio = minio;
        this.props = props;
    }

    public String presignedUrl(String objectKey) {
        try {
            return minio.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET)
                    .bucket(props.segmentsBucket())
                    .object(objectKey)
                    .expiry((int) props.presignTtl().toSeconds(), TimeUnit.SECONDS)
                    .build());
        } catch (Exception e) {
            throw new IllegalStateException("Не удалось подписать URL для " + objectKey, e);
        }
    }
}
