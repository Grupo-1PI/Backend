package sptech.school.backend.dto.BackupDto;

import java.time.LocalDateTime;
import java.util.Map;

public class LimpezaResponseDto {

    private Integer mesesRetencao;
    private LocalDateTime dataCorte;
    private Integer agendamentosRemovidos;
    private Map<String, Integer> registrosRemovidosPorTabela;
    private Integer totalRegistrosRemovidos;

    public LimpezaResponseDto() {
    }

    public LimpezaResponseDto(Integer mesesRetencao, LocalDateTime dataCorte, Integer agendamentosRemovidos,
                              Map<String, Integer> registrosRemovidosPorTabela, Integer totalRegistrosRemovidos) {
        this.mesesRetencao = mesesRetencao;
        this.dataCorte = dataCorte;
        this.agendamentosRemovidos = agendamentosRemovidos;
        this.registrosRemovidosPorTabela = registrosRemovidosPorTabela;
        this.totalRegistrosRemovidos = totalRegistrosRemovidos;
    }

    public Integer getMesesRetencao() {
        return mesesRetencao;
    }

    public void setMesesRetencao(Integer mesesRetencao) {
        this.mesesRetencao = mesesRetencao;
    }

    public LocalDateTime getDataCorte() {
        return dataCorte;
    }

    public void setDataCorte(LocalDateTime dataCorte) {
        this.dataCorte = dataCorte;
    }

    public Integer getAgendamentosRemovidos() {
        return agendamentosRemovidos;
    }

    public void setAgendamentosRemovidos(Integer agendamentosRemovidos) {
        this.agendamentosRemovidos = agendamentosRemovidos;
    }

    public Map<String, Integer> getRegistrosRemovidosPorTabela() {
        return registrosRemovidosPorTabela;
    }

    public void setRegistrosRemovidosPorTabela(Map<String, Integer> registrosRemovidosPorTabela) {
        this.registrosRemovidosPorTabela = registrosRemovidosPorTabela;
    }

    public Integer getTotalRegistrosRemovidos() {
        return totalRegistrosRemovidos;
    }

    public void setTotalRegistrosRemovidos(Integer totalRegistrosRemovidos) {
        this.totalRegistrosRemovidos = totalRegistrosRemovidos;
    }
}
