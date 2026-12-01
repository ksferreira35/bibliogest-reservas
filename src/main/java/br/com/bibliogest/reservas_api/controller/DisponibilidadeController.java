package br.com.bibliogest.reservas_api.controller;

import br.com.bibliogest.reservas_api.dto.DisponibilidadeResponse;
import br.com.bibliogest.reservas_api.service.ReservaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.regex.Pattern;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Disponibilidade")
@RequestMapping("/api/v1/obras")
public class DisponibilidadeController {
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private final ReservaService service;

    public DisponibilidadeController(ReservaService service) {
        this.service = service;
    }

    @Operation(
        summary = "Consultar disponibilidade de exemplares",
        description = "Requer JWT com a função LEITOR ou BIBLIOTECARIO. Combina os exemplares do Acervo com as reservas ativas.",
        security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Operação concluída.",
        useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "JWT ausente, inválido ou expirado.", content = @Content)
    @ApiResponse(responseCode = "403", description = "Função insuficiente para a operação.", content = @Content)
    @ApiResponse(responseCode = "400", description = "Identificador da obra inválido.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Obra não encontrada.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "Acervo indisponível.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{obraId}/disponibilidade")
    public DisponibilidadeResponse disponibilidade(@PathVariable String obraId, Authentication auth) {
        if (!ID.matcher(obraId).matches()) {
            throw new IllegalArgumentException("obraId inválido.");
        }
        var jwt = (Jwt) auth.getPrincipal();
        return DisponibilidadeResponse.de(obraId, service.disponibilidadeDaObra(obraId, jwt.getTokenValue()));
    }
}
