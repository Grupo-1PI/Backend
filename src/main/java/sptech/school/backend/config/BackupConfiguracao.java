package sptech.school.backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import sptech.school.backend.exception.RegraNegocioException;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Configuracao do backup do banco, toda injetada por variaveis de ambiente
 * (definidas na infraestrutura atraves das variaveis do GitHub):
 *
 * <ul>
 *   <li>{@code BACKUP_ENABLED} - liga/desliga o cron de backup</li>
 *   <li>{@code BACKUP_CRON} - quando o backup recorrente roda (cron do Spring)</li>
 *   <li>{@code BACKUP_RETENTION_MONTHS} - quantos meses de dados sao mantidos</li>
 *   <li>{@code BACKUP_TABELAS_COMPLETAS} - tabelas do backup completo (CSV)</li>
 *   <li>{@code BACKUP_TABELAS_AGENDAMENTO} - tabelas do backup de agendamentos (CSV)</li>
 *   <li>{@code BACKUP_S3_BUCKET} / {@code BACKUP_S3_PREFIX} - destino na S3</li>
 * </ul>
 */
@Component
public class BackupConfiguracao {

    /**
     * Seguranca: nomes de tabela vem de variavel de ambiente e vao para dentro
     * de SQL dinamico, entao so passa alfanumerico e sublinhado (sem espaco,
     * acento, ponto e virgula etc.).
     */
    private static final Pattern TABELA_VALIDA = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{0,63}$");

    private final boolean habilitado;
    private final String cron;
    private final int mesesRetencao;
    private final List<String> tabelasCompletas;
    private final List<String> tabelasAgendamento;
    private final String bucket;
    private final String prefixo;

    public BackupConfiguracao(
            @Value("${backup.enabled:true}") boolean habilitado,
            @Value("${backup.cron:0 0 3 * * *}") String cron,
            @Value("${backup.retention-months:3}") int mesesRetencao,
            @Value("${backup.tabelas.completas:}") String tabelasCompletas,
            @Value("${backup.tabelas.agendamento:}") String tabelasAgendamento,
            @Value("${backup.s3.bucket:}") String bucket,
            @Value("${backup.s3.prefix:backups}") String prefixo) {

        if (mesesRetencao < 1) {
            throw new IllegalArgumentException("BACKUP_RETENTION_MONTHS deve ser maior ou igual a 1");
        }
        if (cron == null || cron.isBlank()) {
            throw new IllegalArgumentException("BACKUP_CRON nao pode ficar vazio");
        }

        this.habilitado = habilitado;
        this.cron = cron;
        this.mesesRetencao = mesesRetencao;
        this.tabelasCompletas = validarTabelas(tabelasCompletas, "BACKUP_TABELAS_COMPLETAS");
        this.tabelasAgendamento = validarTabelas(tabelasAgendamento, "BACKUP_TABELAS_AGENDAMENTO");
        this.bucket = bucket == null ? "" : bucket.trim();
        this.prefixo = (prefixo == null || prefixo.isBlank()) ? "backups" : prefixo.trim();
    }

    private List<String> validarTabelas(String csv, String variavel) {
        if (csv == null || csv.isBlank()) {
            throw new RegraNegocioException(variavel + " deve listar ao menos uma tabela");
        }
        List<String> tabelas = Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(tabela -> !tabela.isEmpty())
                .toList();

        for (String tabela : tabelas) {
            if (!TABELA_VALIDA.matcher(tabela).matches()) {
                throw new RegraNegocioException(variavel + " contem nome de tabela invalido: " + tabela);
            }
        }
        return List.copyOf(tabelas);
    }

    public boolean isHabilitado() {
        return habilitado;
    }

    public String getCron() {
        return cron;
    }

    public int getMesesRetencao() {
        return mesesRetencao;
    }

    public List<String> getTabelasCompletas() {
        return tabelasCompletas;
    }

    public List<String> getTabelasAgendamento() {
        return tabelasAgendamento;
    }

    public String getBucket() {
        return bucket;
    }

    public String getPrefixo() {
        return prefixo;
    }

    /**
     * Valida um nome de tabela vindo de fora (usado pelo gerador de dump).
     */
    public static String validarNomeTabela(String tabela) {
        if (tabela == null || !TABELA_VALIDA.matcher(tabela).matches()) {
            throw new RegraNegocioException("Nome de tabela invalido para backup: " + tabela);
        }
        return tabela;
    }
}
