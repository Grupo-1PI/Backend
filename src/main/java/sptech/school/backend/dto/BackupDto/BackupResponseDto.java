package sptech.school.backend.dto.BackupDto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class BackupResponseDto {

    private String tipo;
    private String bucket;
    private String chave;
    private String uri;
    private List<String> tabelas;
    private Map<String, Long> linhasPorTabela;
    private Long totalLinhas;
    private Long tamanhoBytes;
    private LocalDateTime dataHora;
    private Long duracaoMs;

    public BackupResponseDto() {
    }

    public BackupResponseDto(String tipo, String bucket, String chave, String uri, List<String> tabelas,
                             Map<String, Long> linhasPorTabela, Long totalLinhas, Long tamanhoBytes,
                             LocalDateTime dataHora, Long duracaoMs) {
        this.tipo = tipo;
        this.bucket = bucket;
        this.chave = chave;
        this.uri = uri;
        this.tabelas = tabelas;
        this.linhasPorTabela = linhasPorTabela;
        this.totalLinhas = totalLinhas;
        this.tamanhoBytes = tamanhoBytes;
        this.dataHora = dataHora;
        this.duracaoMs = duracaoMs;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public String getBucket() {
        return bucket;
    }

    public void setBucket(String bucket) {
        this.bucket = bucket;
    }

    public String getChave() {
        return chave;
    }

    public void setChave(String chave) {
        this.chave = chave;
    }

    public String getUri() {
        return uri;
    }

    public void setUri(String uri) {
        this.uri = uri;
    }

    public List<String> getTabelas() {
        return tabelas;
    }

    public void setTabelas(List<String> tabelas) {
        this.tabelas = tabelas;
    }

    public Map<String, Long> getLinhasPorTabela() {
        return linhasPorTabela;
    }

    public void setLinhasPorTabela(Map<String, Long> linhasPorTabela) {
        this.linhasPorTabela = linhasPorTabela;
    }

    public Long getTotalLinhas() {
        return totalLinhas;
    }

    public void setTotalLinhas(Long totalLinhas) {
        this.totalLinhas = totalLinhas;
    }

    public Long getTamanhoBytes() {
        return tamanhoBytes;
    }

    public void setTamanhoBytes(Long tamanhoBytes) {
        this.tamanhoBytes = tamanhoBytes;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }

    public void setDataHora(LocalDateTime dataHora) {
        this.dataHora = dataHora;
    }

    public Long getDuracaoMs() {
        return duracaoMs;
    }

    public void setDuracaoMs(Long duracaoMs) {
        this.duracaoMs = duracaoMs;
    }
}
