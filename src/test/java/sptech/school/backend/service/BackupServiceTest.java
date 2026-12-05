package sptech.school.backend.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import sptech.school.backend.config.BackupConfiguracao;
import sptech.school.backend.dto.BackupDto.BackupResponseDto;
import sptech.school.backend.dto.BackupDto.LimpezaResponseDto;
import sptech.school.backend.dto.BackupDto.RotinaRecorrenteResponseDto;
import sptech.school.backend.exception.ConflitoException;
import sptech.school.backend.exception.RegraNegocioException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@ExtendWith(MockitoExtension.class)
@DisplayName("Service unitario - BackupService")
class BackupServiceTest {

    @Mock
    private BackupConfiguracao configuracao;

    @Mock
    private GeradorDumpService gerador;

    @Mock
    private S3BackupService armazenamento;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private BackupService service;

    @DisplayName("Unidade: BackupService | Cenario: backup completo | Dados: bucket e tabelas configurados | Verifica: deve gerar dump e enviar para o S3")
    @Test
    void executarBackupCompleto_deveGerarDumpEEnviarParaOS3() {
        List<String> tabelas = List.of("agendamento", "cliente");
        Mockito.when(configuracao.getTabelasCompletas()).thenReturn(tabelas);
        prepararDump(tabelas);

        BackupResponseDto resposta = service.executarBackupCompleto();

        Assertions.assertEquals("completo", resposta.getTipo());
        Assertions.assertEquals("taotenshin-backup", resposta.getBucket());
        Assertions.assertEquals(7L, resposta.getTotalLinhas().longValue());
        Assertions.assertEquals(tabelas, resposta.getTabelas());
        Assertions.assertEquals(Map.of("agendamento", 5L, "cliente", 2L), resposta.getLinhasPorTabela());
        Assertions.assertTrue(resposta.getChave().contains("backup-completo-"));
        Assertions.assertTrue(resposta.getUri().startsWith("s3://taotenshin-backup/backups/"));
        Mockito.verify(gerador).gerarDump("completo", tabelas);
    }

    @DisplayName("Unidade: BackupService | Cenario: backup de agendamentos | Dados: tabelas de nucleo e contexto | Verifica: deve usar BACKUP_TABELAS_AGENDAMENTO")
    @Test
    void executarBackupAgendamentos_deveUsarTabelasDeAgendamento() {
        List<String> tabelas = List.of("agendamento", "funcionario_agendamento", "atendimento_servico");
        Mockito.when(configuracao.getTabelasAgendamento()).thenReturn(tabelas);
        prepararDump(tabelas);

        BackupResponseDto resposta = service.executarBackupAgendamentos();

        Assertions.assertEquals("agendamentos", resposta.getTipo());
        Assertions.assertTrue(resposta.getChave().contains("backup-agendamentos-"));
        Mockito.verify(gerador).gerarDump("agendamentos", tabelas);
        Mockito.verify(configuracao, Mockito.never()).getTabelasCompletas();
    }

    @DisplayName("Unidade: BackupService | Cenario: backup em andamento | Dados: segunda chamada durante execucao | Verifica: deve falhar com 409")
    @Test
    void executarBackup_quandoJaExecutando_deveFalharComConflito() {
        Mockito.when(configuracao.getBucket()).thenReturn("taotenshin-backup");
        Mockito.when(configuracao.getPrefixo()).thenReturn("backups");
        Mockito.when(configuracao.getTabelasCompletas()).thenReturn(List.of("agendamento"));
        Mockito.when(gerador.gerarDump(Mockito.anyString(), Mockito.anyList()))
                .thenReturn(new GeradorDumpService.DumpResultado("-- dump", Map.of("agendamento", 1L), 1L,
                        List.of("agendamento")));
        Mockito.when(armazenamento.enviar(Mockito.anyString(), Mockito.anyString(), Mockito.anyString()))
                .thenAnswer(invocacao -> {
                    // tenta iniciar um segundo backup no meio do primeiro
                    service.executarBackupAgendamentos();
                    return "s3://taotenshin-backup/backups/x.sql";
                });

        ConflitoException excecao = Assertions.assertThrows(ConflitoException.class,
                () -> service.executarBackupCompleto());

        Assertions.assertTrue(excecao.getMessage().contains("Ja existe um backup"));
    }

    @DisplayName("Unidade: BackupService | Cenario: bucket ausente | Dados: BACKUP_S3_BUCKET vazio | Verifica: deve falhar antes de gerar dump")
    @Test
    void executarBackup_quandoBucketNaoConfigurado_deveFalharAntesDoDump() {
        Mockito.when(configuracao.getBucket()).thenReturn("");

        Assertions.assertThrows(RegraNegocioException.class, () -> service.executarBackupCompleto());

        Mockito.verifyNoInteractions(gerador, armazenamento);
    }

    @DisplayName("Unidade: BackupService | Cenario: limpeza da retencao | Dados: 3 meses com vinculos | Verifica: deve remover em cascata, filhos antes do pai")
    @Test
    void limparAgendamentosAntigos_deveRemoverEmCascata() {
        Mockito.when(configuracao.getMesesRetencao()).thenReturn(3);
        Mockito.when(jdbcTemplate.update(Mockito.anyString(), Mockito.any(LocalDateTime.class)))
                .thenReturn(2, 1, 4);

        LocalDateTime antes = LocalDateTime.now().minusMonths(3);
        LimpezaResponseDto resposta = service.limparAgendamentosAntigos();
        LocalDateTime depois = LocalDateTime.now().minusMonths(3);

        Assertions.assertEquals(3, resposta.getMesesRetencao().intValue());
        Assertions.assertEquals(4, resposta.getAgendamentosRemovidos().intValue());
        Assertions.assertEquals(7, resposta.getTotalRegistrosRemovidos().intValue());
        Assertions.assertEquals(Integer.valueOf(2), resposta.getRegistrosRemovidosPorTabela().get("funcionario_agendamento"));
        Assertions.assertEquals(Integer.valueOf(1), resposta.getRegistrosRemovidosPorTabela().get("atendimento_servico"));
        Assertions.assertFalse(resposta.getDataCorte().isBefore(antes.minusSeconds(1)));
        Assertions.assertFalse(resposta.getDataCorte().isAfter(depois.plusSeconds(1)));

        InOrder ordem = Mockito.inOrder(jdbcTemplate);
        ordem.verify(jdbcTemplate).update(Mockito.contains("funcionario_agendamento"),
                Mockito.any(LocalDateTime.class));
        ordem.verify(jdbcTemplate).update(Mockito.contains("atendimento_servico"),
                Mockito.any(LocalDateTime.class));
        ordem.verify(jdbcTemplate).update(Mockito.contains("DELETE FROM agendamento"),
                Mockito.any(LocalDateTime.class));
    }

    @DisplayName("Unidade: BackupService | Cenario: rotina recorrente | Dados: backup bem-sucedido | Verifica: deve fazer backup e depois limpar")
    @Test
    void executarRotinaRecorrente_deveFazerBackupEDepoisLimpar() {
        List<String> tabelas = List.of("agendamento", "cliente");
        Mockito.when(configuracao.getTabelasAgendamento()).thenReturn(tabelas);
        prepararDump(tabelas);
        Mockito.when(configuracao.getMesesRetencao()).thenReturn(3);
        Mockito.when(jdbcTemplate.update(Mockito.anyString(), Mockito.any(LocalDateTime.class)))
                .thenReturn(0, 0, 10);

        RotinaRecorrenteResponseDto resposta = service.executarRotinaRecorrente();

        Assertions.assertNotNull(resposta.getBackup());
        Assertions.assertNotNull(resposta.getLimpeza());
        Assertions.assertEquals("agendamentos", resposta.getBackup().getTipo());
        Assertions.assertEquals(10, resposta.getLimpeza().getAgendamentosRemovidos().intValue());
        Mockito.verify(jdbcTemplate, Mockito.times(3))
                .update(Mockito.anyString(), Mockito.any(LocalDateTime.class));
    }

    @DisplayName("Unidade: BackupService | Cenario: rotina recorrente | Dados: backup falhou | Verifica: nao deve limpar nada")
    @Test
    void executarRotinaRecorrente_quandoBackupFalha_naoDeveLimpar() {
        Mockito.when(configuracao.getBucket()).thenReturn("taotenshin-backup");
        Mockito.when(configuracao.getTabelasAgendamento()).thenReturn(List.of("agendamento"));
        Mockito.when(gerador.gerarDump(Mockito.anyString(), Mockito.anyList()))
                .thenThrow(new RegraNegocioException("Tabela inexistente: agendamento"));

        Assertions.assertThrows(RegraNegocioException.class, () -> service.executarRotinaRecorrente());

        Mockito.verifyNoInteractions(jdbcTemplate);
        Mockito.verify(configuracao, Mockito.never()).getMesesRetencao();
    }

    private void prepararDump(List<String> tabelas) {
        Map<String, Long> linhas = Map.of("agendamento", 5L, "cliente", 2L);
        Mockito.when(configuracao.getBucket()).thenReturn("taotenshin-backup");
        Mockito.when(configuracao.getPrefixo()).thenReturn("backups");
        Mockito.when(gerador.gerarDump(Mockito.anyString(), Mockito.eq(tabelas)))
                .thenReturn(new GeradorDumpService.DumpResultado("-- dump", linhas, 7L, tabelas));
        Mockito.when(armazenamento.enviar(Mockito.anyString(), Mockito.anyString(), Mockito.anyString()))
                .thenReturn("s3://taotenshin-backup/backups/x.sql");
    }
}
