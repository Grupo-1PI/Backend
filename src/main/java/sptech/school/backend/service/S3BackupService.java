package sptech.school.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import sptech.school.backend.exception.RegraNegocioException;

import java.nio.charset.StandardCharsets;

/**
 * Envia os dumps de backup para a bucket S3 de backup do projeto.
 *
 * <p>Credenciais seguem a cadeia padrao do SDK AWS: variaveis de ambiente
 * {@code AWS_ACCESS_KEY_ID} / {@code AWS_SECRET_ACCESS_KEY} (injetadas pela
 * infraestrutura a partir dos Secrets do GitHub) ou, na ausencia delas, o
 * instance profile da EC2.</p>
 */
@Service
public class S3BackupService {

    private static final Logger LOGGER = LoggerFactory.getLogger(S3BackupService.class);

    private final S3Client s3Client;

    public S3BackupService(@Value("${aws.region:us-east-1}") String regiao) {
        this.s3Client = S3Client.builder()
                .region(Region.of(regiao))
                .build();
    }

    /**
     * Faz o upload do conteudo do dump para {@code s3://bucket/chave}.
     *
     * @return a URI do objeto gravado
     */
    public String enviar(String bucket, String chave, String conteudo) {
        if (bucket == null || bucket.isBlank()) {
            throw new RegraNegocioException(
                    "BACKUP_S3_BUCKET nao configurado: defina a variavel de ambiente da bucket de backup");
        }
        if (chave == null || chave.isBlank()) {
            throw new RegraNegocioException("Chave S3 invalida para o backup");
        }

        PutObjectRequest requisicao = PutObjectRequest.builder()
                .bucket(bucket)
                .key(chave)
                .contentType("application/sql")
                .build();

        try {
            s3Client.putObject(requisicao,
                    RequestBody.fromString(conteudo, StandardCharsets.UTF_8));
        } catch (RuntimeException e) {
            LOGGER.error("Falha ao enviar backup para s3://{}/{}: {}", bucket, chave, e.getMessage());
            throw new RegraNegocioException("Falha ao enviar o backup para o S3: " + e.getMessage());
        }

        String uri = "s3://" + bucket + "/" + chave;
        LOGGER.info("Backup enviado para {}", uri);
        return uri;
    }
}
