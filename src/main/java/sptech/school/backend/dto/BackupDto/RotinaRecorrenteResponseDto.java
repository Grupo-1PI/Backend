package sptech.school.backend.dto.BackupDto;

public class RotinaRecorrenteResponseDto {

    private BackupResponseDto backup;
    private LimpezaResponseDto limpeza;

    public RotinaRecorrenteResponseDto() {
    }

    public RotinaRecorrenteResponseDto(BackupResponseDto backup, LimpezaResponseDto limpeza) {
        this.backup = backup;
        this.limpeza = limpeza;
    }

    public BackupResponseDto getBackup() {
        return backup;
    }

    public void setBackup(BackupResponseDto backup) {
        this.backup = backup;
    }

    public LimpezaResponseDto getLimpeza() {
        return limpeza;
    }

    public void setLimpeza(LimpezaResponseDto limpeza) {
        this.limpeza = limpeza;
    }
}
