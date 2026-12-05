package sptech.school.backend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import sptech.school.backend.config.BackupConfiguracao;
import sptech.school.backend.dto.BackupDto.BackupResponseDto;
import sptech.school.backend.dto.BackupDto.LimpezaResponseDto;
import sptech.school.backend.dto.BackupDto.RotinaRecorrenteResponseDto;
import sptech.school.backend.exception.ConflitoException;
import sptech.school.backend.exception.GlobalExceptionHandler;
import sptech.school.backend.service.BackupService;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Controller unitario - BackupController")
class BackupControllerTest {

    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    @InjectMocks
    private BackupController backupController;

    @Mock
    private BackupService backupService;

    @Mock
    private BackupConfiguracao configuracao;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(backupController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @DisplayName("Unidade: BackupController | Cenario: get configuracao | Dados: variaveis carregadas | Verifica: deve retornar 200 com cron e tabelas")
    @Test
    void getBackup_deveRetornar200ComConfiguracao() throws Exception {
        Mockito.when(configuracao.isHabilitado()).thenReturn(true);
        Mockito.when(configuracao.getCron()).thenReturn("0 0 3 * * *");
        Mockito.when(configuracao.getMesesRetencao()).thenReturn(3);
        Mockito.when(configuracao.getBucket()).thenReturn("taotenshin-backup");
        Mockito.when(configuracao.getPrefixo()).thenReturn("backups");
        Mockito.when(configuracao.getTabelasCompletas()).thenReturn(List.of("agendamento"));
        Mockito.when(configuracao.getTabelasAgendamento()).thenReturn(List.of("agendamento", "cliente"));

        mockMvc.perform(get("/backup"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.habilitado").value(true))
                .andExpect(jsonPath("$.cron").value("0 0 3 * * *"))
                .andExpect(jsonPath("$.mesesRetencao").value(3))
                .andExpect(jsonPath("$.bucket").value("taotenshin-backup"))
                .andExpect(jsonPath("$.tabelasAgendamento[1]").value("cliente"));
    }

    @DisplayName("Unidade: BackupController | Cenario: post backup completo | Dados: dump pronto | Verifica: deve retornar 200 com a URI")
    @Test
    void postBackupCompleto_deveRetornar200() throws Exception {
        Mockito.when(backupService.executarBackupCompleto()).thenReturn(backup("completo"));

        mockMvc.perform(post("/backup/completo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("completo"))
                .andExpect(jsonPath("$.uri").value("s3://taotenshin-backup/backups/backup.sql"));
    }

    @DisplayName("Unidade: BackupController | Cenario: post backup de agendamentos | Dados: dump pronto | Verifica: deve retornar 200")
    @Test
    void postBackupAgendamentos_deveRetornar200() throws Exception {
        Mockito.when(backupService.executarBackupAgendamentos()).thenReturn(backup("agendamentos"));

        mockMvc.perform(post("/backup/agendamentos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("agendamentos"))
                .andExpect(jsonPath("$.totalLinhas").value(5));
    }

    @DisplayName("Unidade: BackupController | Cenario: post limpeza | Dados: 4 agendamentos removidos | Verifica: deve retornar 200 com totais")
    @Test
    void postLimpeza_deveRetornar200() throws Exception {
        Mockito.when(backupService.limparAgendamentosAntigos())
                .thenReturn(new LimpezaResponseDto(3, LocalDateTime.of(2026, 9, 5, 0, 0), 4,
                        Map.of("agendamento", 4), 6));

        mockMvc.perform(post("/backup/agendamentos/limpeza"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mesesRetencao").value(3))
                .andExpect(jsonPath("$.agendamentosRemovidos").value(4))
                .andExpect(jsonPath("$.totalRegistrosRemovidos").value(6));
    }

    @DisplayName("Unidade: BackupController | Cenario: post rotina | Dados: backup e limpeza concluidos | Verifica: deve retornar 200 com as duas partes")
    @Test
    void postRotina_deveRetornar200() throws Exception {
        RotinaRecorrenteResponseDto resposta = new RotinaRecorrenteResponseDto(
                backup("agendamentos"),
                new LimpezaResponseDto(3, LocalDateTime.now(), 2, Map.of("agendamento", 2), 3));
        Mockito.when(backupService.executarRotinaRecorrente()).thenReturn(resposta);

        mockMvc.perform(post("/backup/rotina"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.backup.tipo").value("agendamentos"))
                .andExpect(jsonPath("$.limpeza.agendamentosRemovidos").value(2));
    }

    @DisplayName("Unidade: BackupController | Cenario: backup ja em execucao | Dados: segunda chamada | Verifica: deve retornar 409")
    @Test
    void postBackup_quandoExecutando_deveRetornar409() throws Exception {
        Mockito.when(backupService.executarBackupCompleto())
                .thenThrow(new ConflitoException("Ja existe um backup ou limpeza em execucao"));

        mockMvc.perform(post("/backup/completo"))
                .andExpect(status().isConflict());
    }

    private BackupResponseDto backup(String tipo) {
        return new BackupResponseDto(tipo, "taotenshin-backup", "backups/backup.sql",
                "s3://taotenshin-backup/backups/backup.sql", List.of("agendamento"),
                Map.of("agendamento", 5L), 5L, 1024L, LocalDateTime.now(), 120L);
    }
}
