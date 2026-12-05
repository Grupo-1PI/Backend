package sptech.school.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import sptech.school.backend.config.BackupConfiguracao;
import sptech.school.backend.exception.RegraNegocioException;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gera dump SQL (DDL + INSERTs) das tabelas solicitadas.
 *
 * <p>O cabecalho do arquivo e explicito: tipo do backup, banco, data/hora,
 * lista de tabelas incluidas e contagem de registros por tabela - o que permite
 * restaurar/auditar o backup sem precisar do banco original por perto.</p>
 *
 * <p>As tabelas vem das variaveis de ambiente e sao validadas com expressao
 * regular antes de entrarem em qualquer SQL dinamico.</p>
 */
@Service
public class GeradorDumpService {

    public static final String TIPO_COMPLETO = "completo";
    public static final String TIPO_AGENDAMENTOS = "agendamentos";

    private static final Logger LOGGER = LoggerFactory.getLogger(GeradorDumpService.class);

    /** Quantidade de linhas por comando INSERT multi-valores. */
    private static final int LINHAS_POR_INSERT = 500;

    private final JdbcTemplate jdbcTemplate;

    public GeradorDumpService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Monta o dump completo das tabelas informadas, na ordem dada
     * (a ordem importa: tabelas pai precisam vir antes das filhas para a
     * restauracao respeitar as chaves estrangeiras).
     */
    public DumpResultado gerarDump(String tipo, List<String> tabelas) {
        if (tabelas == null || tabelas.isEmpty()) {
            throw new RegraNegocioException("Nenhuma tabela informada para o backup");
        }

        List<String> tabelasValidadas = tabelas.stream()
                .map(BackupConfiguracao::validarNomeTabela)
                .toList();

        String banco = consultarBanco();
        Map<String, Long> linhasPorTabela = new LinkedHashMap<>();
        StringBuilder corpo = new StringBuilder();

        for (String tabela : tabelasValidadas) {
            long linhas = montarTabela(corpo, tabela);
            linhasPorTabela.put(tabela, linhas);
        }

        long totalLinhas = linhasPorTabela.values().stream().mapToLong(Long::longValue).sum();
        String cabecalho = montarCabecalho(tipo, banco, tabelasValidadas, linhasPorTabela, totalLinhas);

        LOGGER.info("Dump gerado: tipo={}, tabelas={}, registros={}", tipo, tabelasValidadas.size(), totalLinhas);
        return new DumpResultado(cabecalho + corpo, linhasPorTabela, totalLinhas, tabelasValidadas);
    }

    private String consultarBanco() {
        try {
            String banco = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);
            return banco == null ? "desconhecido" : banco;
        } catch (RuntimeException e) {
            return "desconhecido";
        }
    }

    /**
     * Escreve DDL (DROP + CREATE) e INSERTs de uma tabela. Devolve a contagem
     * de linhas exportadas.
     */
    private long montarTabela(StringBuilder corpo, String tabela) {
        corpo.append("\n-- ---------------------------------------------------------------\n");
        corpo.append("-- Tabela: ").append(tabela).append("\n");
        corpo.append("-- ---------------------------------------------------------------\n");

        String ddl = consultarDdl(tabela);
        corpo.append("DROP TABLE IF EXISTS `").append(tabela).append("`;\n");
        corpo.append(ddl).append(";\n");

        List<Map<String, Object>> linhas;
        try {
            linhas = jdbcTemplate.queryForList("SELECT * FROM `" + tabela + "`");
        } catch (RuntimeException e) {
            throw new RegraNegocioException("Falha ao ler a tabela " + tabela + ": " + e.getMessage());
        }

        if (linhas.isEmpty()) {
            corpo.append("-- (tabela vazia, nenhum dado para exportar)\n");
            return 0;
        }

        List<String> colunas = new ArrayList<>(linhas.get(0).keySet());
        int total = linhas.size();
        for (int inicio = 0; inicio < total; inicio += LINHAS_POR_INSERT) {
            List<Map<String, Object>> lote =
                    linhas.subList(inicio, Math.min(inicio + LINHAS_POR_INSERT, total));
            corpo.append(montarInsert(tabela, colunas, lote)).append("\n");
        }
        return total;
    }

    private String consultarDdl(String tabela) {
        try {
            Map<String, Object> resultado =
                    jdbcTemplate.queryForMap("SHOW CREATE TABLE `" + tabela + "`");
            for (Map.Entry<String, Object> coluna : resultado.entrySet()) {
                if (coluna.getKey().equalsIgnoreCase("Create Table")) {
                    return String.valueOf(coluna.getValue());
                }
            }
            throw new RegraNegocioException("Nao foi possivel obter o DDL da tabela " + tabela);
        } catch (RegraNegocioException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new RegraNegocioException("Tabela inexistente ou inacessivel: " + tabela);
        }
    }

    private String montarInsert(String tabela, List<String> colunas, List<Map<String, Object>> lote) {
        StringBuilder sql = new StringBuilder("INSERT INTO `").append(tabela).append("` (");
        for (int i = 0; i < colunas.size(); i++) {
            if (i > 0) {
                sql.append(",");
            }
            sql.append("`").append(colunas.get(i)).append("`");
        }
        sql.append(") VALUES\n");

        for (int i = 0; i < lote.size(); i++) {
            Map<String, Object> linha = lote.get(i);
            sql.append(i > 0 ? ",\n" : "");
            sql.append("(");
            for (int c = 0; c < colunas.size(); c++) {
                if (c > 0) {
                    sql.append(",");
                }
                sql.append(formatarValor(linha.get(colunas.get(c))));
            }
            sql.append(")");
        }
        return sql.toString();
    }

    /**
     * Converte o valor Java para uma literal SQL segura no MySQL.
     * Aspas sao escapadas como {@code ''} (valido em qualquer modo do MySQL) e
     * barra invertida como {@code \\} (modo padrao do MySQL usado no projeto).
     */
    private String formatarValor(Object valor) {
        if (valor == null) {
            return "NULL";
        }
        if (valor instanceof Boolean boleando) {
            return boleando ? "1" : "0";
        }
        if (valor instanceof Number) {
            // Sem aspas: MySQL ja faz a conversao correta para colunas numericas
            return valor.toString();
        }
        if (valor instanceof LocalDate || valor instanceof LocalTime) {
            return "'" + valor + "'";
        }
        if (valor instanceof LocalDateTime dataHora) {
            return "'" + dataHora.toString().replace('T', ' ') + "'";
        }
        if (valor instanceof Timestamp timestamp) {
            return "'" + timestamp.toLocalDateTime().toString().replace('T', ' ') + "'";
        }
        if (valor instanceof java.sql.Date data) {
            return "'" + data.toLocalDate() + "'";
        }
        if (valor instanceof java.sql.Time hora) {
            return "'" + hora.toLocalTime() + "'";
        }
        if (valor instanceof byte[] bytes) {
            StringBuilder hex = new StringBuilder("0x");
            for (byte b : bytes) {
                hex.append(String.format("%02X", b));
            }
            return hex.toString();
        }
        return "'" + escapar(valor.toString()) + "'";
    }

    private String escapar(String texto) {
        return texto.replace("\\", "\\\\").replace("'", "''");
    }

    private String montarCabecalho(String tipo, String banco, List<String> tabelas,
                                   Map<String, Long> linhasPorTabela, long totalLinhas) {
        StringBuilder cabecalho = new StringBuilder();
        cabecalho.append("-- =====================================================================\n");
        cabecalho.append("-- Tao Tenshin - Backup do banco de dados\n");
        cabecalho.append("-- Tipo      : ").append(tipo.toUpperCase()).append("\n");
        cabecalho.append("-- Banco     : ").append(banco).append("\n");
        cabecalho.append("-- Gerado em : ").append(Instant.now()).append("\n");
        cabecalho.append("-- Tabelas (").append(tabelas.size()).append("): ")
                .append(String.join(", ", tabelas)).append("\n");
        cabecalho.append("-- Registros por tabela:\n");
        linhasPorTabela.forEach((tabela, linhas) ->
                cabecalho.append("--   ").append(tabela).append(": ").append(linhas).append("\n"));
        cabecalho.append("-- Total     : ").append(totalLinhas).append(" registros\n");
        cabecalho.append("-- Restaurar : mysql -h <host> -u <usuario> -p <banco> < arquivo.sql\n");
        cabecalho.append("-- =====================================================================\n");
        return cabecalho.toString();
    }

    /**
     * Resultado de um dump: conteudo do arquivo + estatisticas para a resposta
     * da API.
     */
    public record DumpResultado(String conteudo, Map<String, Long> linhasPorTabela,
                                long totalLinhas, List<String> tabelas) {
    }
}
