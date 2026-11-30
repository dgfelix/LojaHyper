package br.edu.utfpr.pb.pw44s.server.controller;

import br.edu.utfpr.pb.pw44s.server.dto.AdminUserDTO;
import br.edu.utfpr.pb.pw44s.server.model.Role;
import br.edu.utfpr.pb.pw44s.server.model.User;
import br.edu.utfpr.pb.pw44s.server.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

/** RF03: endpoints administrativos de usuarios. Acesso restrito a ROLE_ADMIN. */
@RestController
@RequestMapping("/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin - Usuarios", description = "Gerenciamento de usuarios pelo ADMIN (RF03)")
public class AdminUserController {

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @Operation(summary = "Lista usuarios com paginacao e filtros opcionais")
    public ResponseEntity<Page<AdminUserDTO>> findAll(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean active,
            Pageable pageable) {
        Page<AdminUserDTO> page = userService.findAllAdmin(search, active, pageable)
                .map(AdminUserDTO::fromEntity);
        return ResponseEntity.ok(page);
    }

    @PatchMapping("/{id}/active")
    @Operation(summary = "Ativa ou desativa um usuario")
    public ResponseEntity<AdminUserDTO> setActive(@PathVariable Long id,
                                                  @RequestBody ActivePayload payload) {
        User saved = userService.setActive(id, payload.active());
        return ResponseEntity.ok(AdminUserDTO.fromEntity(saved));
    }

    @PatchMapping("/{id}/roles")
    @Operation(summary = "Atribui perfis ao usuario")
    public ResponseEntity<AdminUserDTO> setRoles(@PathVariable Long id,
                                                 @RequestBody RolesPayload payload) {
        User saved = userService.setRoles(id, payload.roles());
        return ResponseEntity.ok(AdminUserDTO.fromEntity(saved));
    }

    public record ActivePayload(@NotNull Boolean active) {}

    public record RolesPayload(Set<Role> roles) {}
}
