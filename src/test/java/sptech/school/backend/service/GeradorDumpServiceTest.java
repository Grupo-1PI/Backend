package sptech.school.backend.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import sptech.school.backend.exception.RegraNegocioException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ExtendWith(MockitoExtension.class)
@DisplayName("Service unitario - GeradorDumpService")
class GeradorDumpServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private GeradorDumpService service;

    @DisplayName("Unidade: GeradorDumpService | Cenario: gerar dump | Dados: tabela com linhas | Verifica: deve montar cabecalho, DDL e INSERTs explicitos")
    @Test
    void gerarDump_deveMontarCabecalhoDDLsEInserts() {
        prepararTabela("agendamento", "CREATE TABLE `agendamento` (`id` int, `observacao` varchar(255))");
        Mockito.when(jdbcTemplate.queryForList("SELECT * FROM `agendamento`"))
                .thenReturn(List.of(linha(1, "Paciente O'Brien")));

        GeradorDumpService.DumpResultado resultado =
                service.gerarDump(GeradorDumpService.TIPO_COMPLETO, List.of("agendamento"));

        String conteudo = resultado.conteudo();
        Assertions.assertTrue(conteudo.contains("-- Tipo      : COMPLETO"));
        Assertions.assertTrue(conteudo.contains("-- Banco     : taotenshin"));
        Assertions.assertTrue(conteudo.contains("-- Tabelas (1): agendamento"));
        Assertions.assertTrue(conteudo.contains("--   agendamento: 1"));
        Assertions.assertTrue(conteudo.contains("DROP TABLE IF EXISTS `agendamento`;"));
        Assertions.assertTrue(conteudo.contains("CREATE TABLE `agendamento`"));
        Assertions.assertTrue(conteudo.contains("INSERT INTO `agendamento`"));
        Assertions.assertTrue(conteudo.contains("Paciente O''Brien"),
                "aspas devem ser escapadas como '' no dump");
        Assertions.assertEquals(1L, resultado.totalLinhas());
        Assertions.assertEquals(1L, resultado.linhasPorTabela().get("agendamento"));
    }

    @DisplayName("Unidade: GeradorDumpService | Cenario: tabela vazia | Dados: SELECT sem linhas | Verifica: deve exportar DDL e marcar como vazia")
    @Test
    void gerarDump_tabelaVazia_deveMarcarComoVazia() {
        prepararTabela("sala", "CREATE TABLE `sala` (`id` int)");
        Mockito.when(jdbcTemplate.queryForList("SELECT * FROM `sala`")).thenReturn(List.of());

        GeradorDumpService.DumpResultado resultado =
                service.gerarDump(GeradorDumpService.TIPO_COMPLETO, List.of("sala"));

        Assertions.assertTrue(resultado.conteudo().contains("-- (tabela vazia, nenhum dado para exportar)"));
        Assertions.assertFalse(resultado.conteudo().contains("INSERT INTO `sala`"));
        Assertions.assertEquals(0L, resultado.totalLinhas());
    }

    @DisplayName("Unidade: GeradorDumpService | Cenario: nome de tabela malicioso | Dados: tabela com ponto e virgula | Verifica: deve rejeitar antes de tocar no banco")
    @Test
    void gerarDump_comNomeTabelaInvalido_deveRejeitarAntesDoBanco() {
        RegraNegocioException excecao = Assertions.assertThrows(RegraNegocioException.class,
                () -> service.gerarDump(GeradorDumpService.TIPO_COMPLETO,
                        List.of("agendamento; DROP TABLE usuario")));

        Assertions.assertTrue(excecao.getMessage().contains("invalido"));
        Mockito.verifyNoInteractions(jdbcTemplate);
    }

    @DisplayName("Unidade: GeradorDumpService | Cenario: tabela inexistente | Dados: SHOW CREATE TABLE sem resultado | Verifica: deve lancar excecao de regra de negocio")
    @Test
    void gerarDump_tabelaInexistente_deveLancarExcecao() {
        Mockito.when(jdbcTemplate.queryForObject("SELECT DATABASE()", String.class)).thenReturn("taotenshin");
        Mockito.when(jdbcTemplate.queryForMap("SHOW CREATE TABLE `nao_existe`"))
                .thenThrow(new EmptyResultDataAccessException("nao existe", 1));

        RegraNegocioException excecao = Assertions.assertThrows(RegraNegocioException.class,
                () -> service.gerarDump(GeradorDumpService.TIPO_AGENDAMENTOS, List.of("nao_existe")));

        Assertions.assertTrue(excecao.getMessage().contains("nao_existe"));
    }

    @DisplayName("Unidade: GeradorDumpService | Cenario: lista vazia | Dados: nenhuma tabela | Verifica: deve lancar excecao")
    @Test
    void gerarDump_listaVazia_deveLancarExcecao() {
        Assertions.assertThrows(RegraNegocioException.class,
                () -> service.gerarDump(GeradorDumpService.TIPO_COMPLETO, List.of()));
    }

    private void prepararTabela(String tabela, String ddl) {
        Mockito.when(jdbcTemplate.queryForObject("SELECT DATABASE()", String.class)).thenReturn("taotenshin");
        Mockito.when(jdbcTemplate.queryForMap("SHOW CREATE TABLE `" + tabela + "`"))
                .thenReturn(Map.of("Table", tabela, "Create Table", ddl));
    }

    private Map<String, Object> linha(Integer id, String observacao) {
        Map<String, Object> linha = new LinkedHashMap<>();
        linha.put("id", id);
        linha.put("observacao", observacao);
        return linha;
    }
}
