package br.edu.utfpr.pb.pw44s.server.controller;

import br.edu.utfpr.pb.pw44s.server.dto.UserResponseDTO;
import br.edu.utfpr.pb.pw44s.server.model.User;
import br.edu.utfpr.pb.pw44s.server.service.UserService;
import br.edu.utfpr.pb.pw44s.server.shared.GenericResponse;
import jakarta.validation.Valid;
import org.modelmapper.ModelMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("users")
public class UserController {

    private final UserService userService;
    private final ModelMapper modelMapper;

    public UserController(UserService userService, ModelMapper modelMapper) {
        this.userService = userService;
        this.modelMapper = modelMapper;
    }

    /** POST /users - Autocadastro publico. Usuario fica inativo ate ADMIN ativar (RF01). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GenericResponse createUser(@RequestBody @Valid User user) {
        User newUser = modelMapper.map(user, User.class);
        userService.save(newUser);

        GenericResponse response = new GenericResponse();
        response.setMessage("Cadastro recebido. Aguarde um administrador ativar seu acesso.");
        return response;
    }

    /** GET /users/activate?token=... - Ativacao via token recebido no e-mail/log (RF01). */
    @GetMapping("/activate")
    public ResponseEntity<GenericResponse> activate(@RequestParam("token") String token) {
        boolean ok = userService.activate(token);
        GenericResponse response = new GenericResponse();
        if (ok) {
            response.setMessage("Conta ativada com sucesso. Voce ja pode fazer login.");
            return ResponseEntity.ok(response);
        }
        response.setMessage("Token invalido ou expirado.");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    /** GET /users - Lista todos os usuarios (requer autenticacao). */
    @GetMapping
    public ResponseEntity<List<UserResponseDTO>> findAll() {
        List<UserResponseDTO> users = userService.findAll()
                .stream()
                .map(UserResponseDTO::new)
                .collect(Collectors.toList());
        return ResponseEntity.ok(users);
    }
}
