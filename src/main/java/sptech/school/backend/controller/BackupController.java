package sptech.school.backend.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sptech.school.backend.config.BackupConfiguracao;
import sptech.school.backend.dto.BackupDto.BackupResponseDto;
import sptech.school.backend.dto.BackupDto.ConfiguracaoBackupResponseDto;
import sptech.school.backend.dto.BackupDto.LimpezaResponseDto;
import sptech.school.backend.dto.BackupDto.RotinaRecorrenteResponseDto;
import sptech.school.backend.service.BackupService;

@Tag(name = "Backup", description = "Backups do banco e limpeza de agendamentos antigos")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/backup")
public class BackupController {

    private final BackupService service;
    private final BackupConfiguracao configuracao;

    public BackupController(BackupService service, BackupConfiguracao configuracao) {
        this.service = service;
        this.configuracao = configuracao;
    }

    @Operation(summary = "Consultar configuracao do backup",
            description = "Retorna as variaveis que orientam o backup: cron, retencao, bucket e tabelas.")
    @ApiResponse(responseCode = "200", description = "Configuracao retornada")
    @GetMapping
    @PreAuthorize("hasAuthority('GERENCIAR_BACKUP')")
    public ResponseEntity<ConfiguracaoBackupResponseDto> consultarConfiguracao() {
        return ResponseEntity.ok(new ConfiguracaoBackupResponseDto(
                configuracao.isHabilitado(),
                configuracao.getCron(),
                configuracao.getMesesRetencao(),
                configuracao.getBucket(),
                configuracao.getPrefixo(),
                configuracao.getTabelasCompletas(),
                configuracao.getTabelasAgendamento()));
    }

    @Operation(summary = "Backup completo do banco",
            description = "Gera dump SQL de todas as tabelas configuradas em BACKUP_TABELAS_COMPLETAS e envia para o S3.")
    @ApiResponse(responseCode = "200", description = "Backup gerado e enviado")
    @ApiResponse(responseCode = "409", description = "Ja existe backup em execucao")
    @PostMapping("/completo")
    @PreAuthorize("hasAuthority('GERENCIAR_BACKUP')")
    public ResponseEntity<BackupResponseDto> backupCompleto() {
        return ResponseEntity.ok(service.executarBackupCompleto());
    }

    @Operation(summary = "Backup dos agendamentos",
            description = "Gera dump das tabelas de agendamento (nucleo + contexto) configuradas em BACKUP_TABELAS_AGENDAMENTO.")
    @ApiResponse(responseCode = "200", description = "Backup gerado e enviado")
    @ApiResponse(responseCode = "409", description = "Ja existe backup em execucao")
    @PostMapping("/agendamentos")
    @PreAuthorize("hasAuthority('GERENCIAR_BACKUP')")
    public ResponseEntity<BackupResponseDto> backupAgendamentos() {
        return ResponseEntity.ok(service.executarBackupAgendamentos());
    }

    @Operation(summary = "Limpar agendamentos antigos",
            description = "Remove do banco os agendamentos anteriores ao retencao configurada (BACKUP_RETENTION_MONTHS), em cascata.")
    @ApiResponse(responseCode = "200", description = "Limpeza executada")
    @ApiResponse(responseCode = "409", description = "Ja existe backup em execucao")
    @PostMapping("/agendamentos/limpeza")
    @PreAuthorize("hasAuthority('GERENCIAR_BACKUP')")
    public ResponseEntity<LimpezaResponseDto> limparAgendamentosAntigos() {
        return ResponseEntity.ok(service.limparAgendamentosAntigos());
    }

    @Operation(summary = "Executar rotina recorrente manualmente",
            description = "Roda na hora o que o cron faz: backup de agendamentos e, se der certo, limpeza da retencao.")
    @ApiResponse(responseCode = "200", description = "Rotina executada")
    @ApiResponse(responseCode = "409", description = "Ja existe backup em execucao")
    @PostMapping("/rotina")
    @PreAuthorize("hasAuthority('GERENCIAR_BACKUP')")
    public ResponseEntity<RotinaRecorrenteResponseDto> executarRotina() {
        return ResponseEntity.ok(service.executarRotinaRecorrente());
    }
}
