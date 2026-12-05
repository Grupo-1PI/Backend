package sptech.school.backend.dto.BackupDto;

import java.util.List;

public class ConfiguracaoBackupResponseDto {

    private Boolean habilitado;
    private String cron;
    private Integer mesesRetencao;
    private String bucket;
    private String prefixo;
    private List<String> tabelasCompletas;
    private List<String> tabelasAgendamento;

    public ConfiguracaoBackupResponseDto() {
    }

    public ConfiguracaoBackupResponseDto(Boolean habilitado, String cron, Integer mesesRetencao, String bucket,
                                          String prefixo, List<String> tabelasCompletas,
                                          List<String> tabelasAgendamento) {
        this.habilitado = habilitado;
        this.cron = cron;
        this.mesesRetencao = mesesRetencao;
        this.bucket = bucket;
        this.prefixo = prefixo;
        this.tabelasCompletas = tabelasCompletas;
        this.tabelasAgendamento = tabelasAgendamento;
    }

    public Boolean getHabilitado() {
        return habilitado;
    }

    public void setHabilitado(Boolean habilitado) {
        this.habilitado = habilitado;
    }

    public String getCron() {
        return cron;
    }

    public void setCron(String cron) {
        this.cron = cron;
    }

    public Integer getMesesRetencao() {
        return mesesRetencao;
    }

    public void setMesesRetencao(Integer mesesRetencao) {
        this.mesesRetencao = mesesRetencao;
    }

    public String getBucket() {
        return bucket;
    }

    public void setBucket(String bucket) {
        this.bucket = bucket;
    }

    public String getPrefixo() {
        return prefixo;
    }

    public void setPrefixo(String prefixo) {
        this.prefixo = prefixo;
    }

    public List<String> getTabelasCompletas() {
        return tabelasCompletas;
    }

    public void setTabelasCompletas(List<String> tabelasCompletas) {
        this.tabelasCompletas = tabelasCompletas;
    }

    public List<String> getTabelasAgendamento() {
        return tabelasAgendamento;
    }

    public void setTabelasAgendamento(List<String> tabelasAgendamento) {
        this.tabelasAgendamento = tabelasAgendamento;
    }
}
