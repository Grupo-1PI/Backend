package sptech.school.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import sptech.school.backend.config.BackupConfiguracao;
import sptech.school.backend.dto.BackupDto.RotinaRecorrenteResponseDto;
import sptech.school.backend.exception.ConflitoException;

/**
 * Executa a rotina de backup recorrente na frequencia definida pela variavel
 * de ambiente {@code BACKUP_CRON} (cron do Spring, 6 campos).
 *
 * <p>Exemplo: {@code 0 0 3 * * *} = todos os dias as 03:00. A rotina faz o
 * backup das tabelas de agendamento e, so depois de concluida com sucesso,
 * remove do banco os agendamentos anteriores a
 * {@code BACKUP_RETENTION_MONTHS} meses.</p>
 *
 * <p>Desligavel com {@code BACKUP_ENABLED=false} (os endpoints continuam
 * disponiveis para disparo manual).</p>
 */
@Component
@EnableScheduling
public class BackupAgendador {

    private static final Logger LOGGER = LoggerFactory.getLogger(BackupAgendador.class);

    private final BackupService service;
    private final BackupConfiguracao configuracao;

    public BackupAgendador(BackupService service, BackupConfiguracao configuracao) {
        this.service = service;
        this.configuracao = configuracao;
    }

    @Scheduled(cron = "${backup.cron:0 0 3 * * *}")
    public void executarRotinaRecorrente() {
        if (!configuracao.isHabilitado()) {
            LOGGER.info("Backup recorrente ignorado: BACKUP_ENABLED=false");
            return;
        }

        try {
            RotinaRecorrenteResponseDto resultado = service.executarRotinaRecorrente();
            LOGGER.info("Backup recorrente finalizado: uri={}, duracaoMs={}, agendamentosRemovidos={}",
                    resultado.getBackup().getUri(),
                    resultado.getBackup().getDuracaoMs(),
                    resultado.getLimpeza().getAgendamentosRemovidos());
        } catch (ConflitoException e) {
            LOGGER.warn("Backup recorrente pulado: {}", e.getMessage());
        } catch (Exception e) {
            LOGGER.error("Backup recorrente falhou: {}", e.getMessage(), e);
        }
    }
}
