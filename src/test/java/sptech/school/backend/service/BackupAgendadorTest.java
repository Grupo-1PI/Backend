package sptech.school.backend.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import sptech.school.backend.config.BackupConfiguracao;
import sptech.school.backend.dto.BackupDto.BackupResponseDto;
import sptech.school.backend.dto.BackupDto.LimpezaResponseDto;
import sptech.school.backend.dto.BackupDto.RotinaRecorrenteResponseDto;
import sptech.school.backend.exception.RegraNegocioException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@ExtendWith(MockitoExtension.class)
@DisplayName("Service unitario - BackupAgendador")
class BackupAgendadorTest {

    @Mock
    private BackupService service;

    @Mock
    private BackupConfiguracao configuracao;

    @InjectMocks
    private BackupAgendador agendador;

    @DisplayName("Unidade: BackupAgendador | Cenario: cron disparado | Dados: BACKUP_ENABLED=true | Verifica: deve executar a rotina")
    @Test
    void executarRotinaRecorrente_quandoHabilitado_deveExecutarRotina() {
        Mockito.when(configuracao.isHabilitado()).thenReturn(true);
        Mockito.when(service.executarRotinaRecorrente()).thenReturn(resposta());

        agendador.executarRotinaRecorrente();

        Mockito.verify(service).executarRotinaRecorrente();
    }

    @DisplayName("Unidade: BackupAgendador | Cenario: cron disparado | Dados: BACKUP_ENABLED=false | Verifica: nao deve executar nada")
    @Test
    void executarRotinaRecorrente_quandoDesabilitado_naoDeveExecutar() {
        Mockito.when(configuracao.isHabilitado()).thenReturn(false);

        agendador.executarRotinaRecorrente();

        Mockito.verifyNoInteractions(service);
    }

    @DisplayName("Unidade: BackupAgendador | Cenario: rotina falhou | Dados: excecao de negocio | Verifica: nao deve propagar para o scheduler")
    @Test
    void executarRotinaRecorrente_quandoFalha_naoDevePropagarExcecao() {
        Mockito.when(configuracao.isHabilitado()).thenReturn(true);
        Mockito.when(service.executarRotinaRecorrente())
                .thenThrow(new RegraNegocioException("BACKUP_S3_BUCKET nao configurado"));

        Assertions.assertDoesNotThrow(() -> agendador.executarRotinaRecorrente());
    }

    private RotinaRecorrenteResponseDto resposta() {
        BackupResponseDto backup = new BackupResponseDto("agendamentos", "bucket", "chave",
                "s3://bucket/chave", List.of("agendamento"), Map.of("agendamento", 1L), 1L, 10L,
                LocalDateTime.now(), 5L);
        LimpezaResponseDto limpeza = new LimpezaResponseDto(3, LocalDateTime.now(), 0, Map.of(), 0);
        return new RotinaRecorrenteResponseDto(backup, limpeza);
    }
}
