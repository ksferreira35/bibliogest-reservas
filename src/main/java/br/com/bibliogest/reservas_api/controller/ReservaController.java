package br.com.bibliogest.reservas_api.controller;

import br.com.bibliogest.reservas_api.dto.CriarReservaRequest;
import br.com.bibliogest.reservas_api.dto.ReservaResponse;
import br.com.bibliogest.reservas_api.entities.EstadoReserva;
import br.com.bibliogest.reservas_api.service.ReservaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Reservas")
@RequestMapping("/api/v1/reservas")
public class ReservaController {
    private static final int MAX_TAMANHO = 100;

    private final ReservaService service;

    public ReservaController(ReservaService service) {
        this.service = service;
    }

    @Operation(
        summary = "Criar reserva",
        description = "Requer JWT com a função LEITOR. O solicitante é identificado pelo JWT. Use os IDs de uma obra e de um exemplar dela.",
        security = @SecurityRequirement(name = "bearerAuth"),
        requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
            required = true,
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = CriarReservaRequest.class),
                examples = @ExampleObject(value = "{\"obraId\": \"00000000-0000-4000-8000-000000000001\", \"exemplarId\": \"00000000-0000-4000-8000-000000000002\"}"))))
    @ApiResponse(responseCode = "201", description = "Recurso criado.",
        useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "JWT ausente, inválido ou expirado.", content = @Content)
    @ApiResponse(responseCode = "403", description = "Função insuficiente para a operação.", content = @Content)
    @ApiResponse(responseCode = "400", description = "Parâmetros inválidos ou corpo da requisição malformado.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Obra ou exemplar não encontrado.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Exemplar indisponível.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "Acervo indisponível.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    public ResponseEntity<ReservaResponse> criar(@Valid @RequestBody CriarReservaRequest req, Authentication auth) {
        var jwt = (Jwt) auth.getPrincipal();
        var reserva = service.criar(jwt.getSubject(), nomeDoLeitor(jwt), req.obraId(), req.exemplarId(), jwt.getTokenValue());
        return ResponseEntity.created(URI.create("/reservas/api/v1/reservas/" + reserva.getId()))
            .body(ReservaResponse.de(reserva));
    }

    @Operation(
        summary = "Listar minhas reservas",
        description = "Requer JWT com a função LEITOR ou BIBLIOTECARIO. Lista paginada das reservas do usuário autenticado.",
        security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Operação concluída.",
        useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "JWT ausente, inválido ou expirado.", content = @Content)
    @ApiResponse(responseCode = "403", description = "Função insuficiente para a operação.", content = @Content)
    @ApiResponse(responseCode = "400", description = "Parâmetros inválidos ou corpo da requisição malformado.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/minhas")
    public List<ReservaResponse> minhas(Authentication auth,
                                 @RequestParam(defaultValue = "0") int pagina,
                                 @RequestParam(defaultValue = "20") int tamanho) {
        return service.minhas(auth.getName(), pagina(pagina), tamanho(tamanho))
            .stream().map(ReservaResponse::de).toList();
    }

    @Operation(
        summary = "Listar reservas do balcão",
        description = "Requer JWT com a função BIBLIOTECARIO. Lista paginada com filtro opcional por estado.",
        security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Operação concluída.",
        useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "JWT ausente, inválido ou expirado.", content = @Content)
    @ApiResponse(responseCode = "403", description = "Função insuficiente para a operação.", content = @Content)
    @ApiResponse(responseCode = "400", description = "Parâmetros inválidos ou corpo da requisição malformado.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping
    @PreAuthorize("hasRole('BIBLIOTECARIO')")
    public List<ReservaResponse> todas(@RequestParam(required = false) EstadoReserva estado,
                                @RequestParam(defaultValue = "0") int pagina,
                                @RequestParam(defaultValue = "20") int tamanho) {
        return service.todas(estado, pagina(pagina), tamanho(tamanho)).stream().map(ReservaResponse::de).toList();
    }

    @Operation(
        summary = "Consultar reserva",
        description = "Requer JWT com a função LEITOR ou BIBLIOTECARIO. Disponível ao titular da reserva ou a um bibliotecário.",
        security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Operação concluída.",
        useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "JWT ausente, inválido ou expirado.", content = @Content)
    @ApiResponse(responseCode = "403", description = "Função insuficiente para a operação.", content = @Content)
    @ApiResponse(responseCode = "400", description = "Parâmetros inválidos ou corpo da requisição malformado.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Reserva inexistente ou fora do acesso do solicitante.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{id}")
    public ReservaResponse buscar(@PathVariable UUID id, Authentication auth) {
        return ReservaResponse.de(service.buscar(id, auth.getName(), bibliotecario(auth)));
    }

    @Operation(
        summary = "Cancelar reserva",
        description = "Requer JWT com a função LEITOR ou BIBLIOTECARIO. O titular ou um bibliotecário pode cancelar uma reserva que aguarda retirada.",
        security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Operação concluída.",
        useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "JWT ausente, inválido ou expirado.", content = @Content)
    @ApiResponse(responseCode = "403", description = "Função insuficiente para a operação.", content = @Content)
    @ApiResponse(responseCode = "400", description = "Parâmetros inválidos ou corpo da requisição malformado.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Reserva inexistente ou fora do acesso do solicitante.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Estado atual incompatível com cancelamento ou alteração concorrente.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping("/{id}/cancelar")
    public ReservaResponse cancelar(@PathVariable UUID id, Authentication auth) {
        return ReservaResponse.de(service.cancelar(id, auth.getName(), bibliotecario(auth)));
    }

    @Operation(
        summary = "Registrar retirada",
        description = "Requer JWT com a função BIBLIOTECARIO. Registra a retirada de uma reserva que aguarda retirada.",
        security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Operação concluída.",
        useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "JWT ausente, inválido ou expirado.", content = @Content)
    @ApiResponse(responseCode = "403", description = "Função insuficiente para a operação.", content = @Content)
    @ApiResponse(responseCode = "400", description = "Parâmetros inválidos ou corpo da requisição malformado.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Reserva não encontrada.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Estado atual incompatível com retirada ou alteração concorrente.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping("/{id}/retirada")
    @PreAuthorize("hasRole('BIBLIOTECARIO')")
    public ReservaResponse retirada(@PathVariable UUID id) {
        return ReservaResponse.de(service.registrarRetirada(id));
    }

    @Operation(
        summary = "Registrar devolução",
        description = "Requer JWT com a função BIBLIOTECARIO. Registra a devolução de um exemplar retirado.",
        security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Operação concluída.",
        useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "JWT ausente, inválido ou expirado.", content = @Content)
    @ApiResponse(responseCode = "403", description = "Função insuficiente para a operação.", content = @Content)
    @ApiResponse(responseCode = "400", description = "Parâmetros inválidos ou corpo da requisição malformado.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Reserva não encontrada.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Estado atual incompatível com devolução ou alteração concorrente.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping("/{id}/devolucao")
    @PreAuthorize("hasRole('BIBLIOTECARIO')")
    public ReservaResponse devolucao(@PathVariable UUID id) {
        return ReservaResponse.de(service.finalizar(id));
    }

    private static String nomeDoLeitor(Jwt jwt) {
        String nome = texto(jwt, "name");
        if (nome.isEmpty()) {
            nome = (texto(jwt, "given_name") + " " + texto(jwt, "family_name")).strip();
        }
        if (nome.isEmpty()) {
            return null;
        }
        int fim = nome.offsetByCodePoints(0, Math.min(255, nome.codePointCount(0, nome.length())));
        return nome.substring(0, fim);
    }

    private static String texto(Jwt jwt, String claim) {
        Object valor = jwt.getClaims().get(claim);
        return valor instanceof String texto ? texto.strip().replaceAll("\\s+", " ") : "";
    }

    private static boolean bibliotecario(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_BIBLIOTECARIO"));
    }

    private static int pagina(int p) {
        return Math.max(p, 0);
    }

    private static int tamanho(int t) {
        return Math.min(Math.max(t, 1), MAX_TAMANHO);
    }
}
