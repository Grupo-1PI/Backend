package sptech.school.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sptech.school.backend.config.BackupConfiguracao;
import sptech.school.backend.dto.BackupDto.BackupResponseDto;
import sptech.school.backend.dto.BackupDto.LimpezaResponseDto;
import sptech.school.backend.dto.BackupDto.RotinaRecorrenteResponseDto;
import sptech.school.backend.exception.ConflitoException;
import sptech.school.backend.exception.RegraNegocioException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Orquestra o backup do banco:
 *
 * <ul>
 *   <li><b>completo</b> - todas as tabelas de {@code BACKUP_TABELAS_COMPLETAS},
 *       disparado por endpoint quando necessario;</li>
 *   <li><b>agendamentos</b> - tabelas de {@code BACKUP_TABELAS_AGENDAMENTO}
 *       (nucleo + contexto), executado pelo cron {@code BACKUP_CRON};</li>
 *   <li><b>limpeza</b> - remocao de agendamentos anteriores a
 *       {@code BACKUP_RETENTION_MONTHS} meses, sempre DEPOIS de um backup
 *       bem-sucedido na rotina recorrente (nunca perde dado sem backup).</li>
 * </ul>
 *
 * <p>Somente uma execucao por vez: uma segunda chamada durante um backup em
 * andamento responde 409.</p>
 */
@Service
public class BackupService {

    public static final String TIPO_COMPLETO = GeradorDumpService.TIPO_COMPLETO;
    public static final String TIPO_AGENDAMENTOS = GeradorDumpService.TIPO_AGENDAMENTOS;

    private static final Logger LOGGER = LoggerFactory.getLogger(BackupService.class);
    private static final DateTimeFormatter SUFIXO_ARQUIVO = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final BackupConfiguracao configuracao;
    private final GeradorDumpService gerador;
    private final S3BackupService armazenamento;
    private final JdbcTemplate jdbcTemplate;

    private final AtomicBoolean execucaoEmAndamento = new AtomicBoolean(false);

    public BackupService(BackupConfiguracao configuracao, GeradorDumpService gerador,
                         S3BackupService armazenamento, JdbcTemplate jdbcTemplate) {
        this.configuracao = configuracao;
        this.gerador = gerador;
        this.armazenamento = armazenamento;
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Backup COMPLETO do banco (todas as tabelas configuradas) - sob demanda.
     */
    public BackupResponseDto executarBackupCompleto() {
        iniciarExecucao();
        try {
            return gerarEEnviar(TIPO_COMPLETO, configuracao.getTabelasCompletas());
        } finally {
            finalizarExecucao();
        }
    }

    /**
     * Backup dos AGENDAMENTOS (nucleo + tabelas de contexto) - o que o cron roda.
     */
    public BackupResponseDto executarBackupAgendamentos() {
        iniciarExecucao();
        try {
            return gerarEEnviar(TIPO_AGENDAMENTOS, configuracao.getTabelasAgendamento());
        } finally {
            finalizarExecucao();
        }
    }

    /**
     * Rotina recorrente (cron): primeiro o backup de agendamentos; so se o
     * backup der certo, remove os agendamentos anteriores ao periodo de
     * retencao para o banco nao fazer volume.
     */
    @Transactional
    public RotinaRecorrenteResponseDto executarRotinaRecorrente() {
        iniciarExecucao();
        try {
            BackupResponseDto backup = gerarEEnviar(TIPO_AGENDAMENTOS, configuracao.getTabelasAgendamento());
            LimpezaResponseDto limpeza = limpar();
            LOGGER.info("Rotina de backup concluida: {} linhas no dump, {} registros removidos",
                    backup.getTotalLinhas(), limpeza.getTotalRegistrosRemovidos());
            return new RotinaRecorrenteResponseDto(backup, limpeza);
        } finally {
            finalizarExecucao();
        }
    }

    /**
     * Remove do banco os agendamentos anteriores ao periodo de retencao,
     * incluindo os vinculos (funcionario_agendamento, atendimento_servico).
     * Pode ser chamada sozinha pelo endpoint.
     */
    @Transactional
    public LimpezaResponseDto limparAgendamentosAntigos() {
        iniciarExecucao();
        try {
            return limpar();
        } finally {
            finalizarExecucao();
        }
    }

    private BackupResponseDto gerarEEnviar(String tipo, List<String> tabelas) {
        if (configuracao.getBucket() == null || configuracao.getBucket().isBlank()) {
            throw new RegraNegocioException(
                    "BACKUP_S3_BUCKET nao configurado: defina a variavel de ambiente da bucket de backup");
        }

        long inicio = System.currentTimeMillis();
        LocalDateTime dataHora = LocalDateTime.now();

        GeradorDumpService.DumpResultado dump = gerador.gerarDump(tipo, tabelas);

        String chave = configuracao.getPrefixo() + "/" + tipo
                + "/backup-" + tipo + "-" + dataHora.format(SUFIXO_ARQUIVO) + ".sql";
        String uri = armazenamento.enviar(configuracao.getBucket(), chave, dump.conteudo());

        long duracao = System.currentTimeMillis() - inicio;
        return new BackupResponseDto(
                tipo,
                configuracao.getBucket(),
                chave,
                uri,
                dump.tabelas(),
                dump.linhasPorTabela(),
                dump.totalLinhas(),
                (long) dump.conteudo().getBytes(java.nio.charset.StandardCharsets.UTF_8).length,
                dataHora,
                duracao);
    }

    /**
     * Limpeza em cascata: os vinculos sao removidos antes do agendamento,
     * pois nao ha ON DELETE CASCADE nas chaves estrangeiras.
     */
    private LimpezaResponseDto limpar() {
        int meses = configuracao.getMesesRetencao();
        LocalDateTime corte = LocalDateTime.now().minusMonths(meses);

        int vinculosFuncionario = jdbcTemplate.update(
                "DELETE FROM funcionario_agendamento "
                        + "WHERE fkAgendamento IN (SELECT id FROM agendamento WHERE data_hora_inicio < ?)",
                corte);

        int vinculosServico = jdbcTemplate.update(
                "DELETE FROM atendimento_servico "
                        + "WHERE fkAgendamento IN (SELECT id FROM agendamento WHERE data_hora_inicio < ?)",
                corte);

        int agendamentos = jdbcTemplate.update(
                "DELETE FROM agendamento WHERE data_hora_inicio < ?", corte);

        Map<String, Integer> removidosPorTabela = new LinkedHashMap<>();
        removidosPorTabela.put("funcionario_agendamento", vinculosFuncionario);
        removidosPorTabela.put("atendimento_servico", vinculosServico);
        removidosPorTabela.put("agendamento", agendamentos);

        int total = vinculosFuncionario + vinculosServico + agendamentos;
        LOGGER.info("Limpeza de agendamentos: {} agendamentos e {} vinculos removidos (corte {})",
                agendamentos, vinculosFuncionario + vinculosServico, corte);

        return new LimpezaResponseDto(meses, corte, agendamentos, removidosPorTabela, total);
    }

    private void iniciarExecucao() {
        if (!execucaoEmAndamento.compareAndSet(false, true)) {
            throw new ConflitoException("Ja existe um backup ou limpeza em execucao");
        }
    }

    private void finalizarExecucao() {
        execucaoEmAndamento.set(false);
    }
}
