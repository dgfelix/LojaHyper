package br.edu.utfpr.pb.pw44s.server.security;

import br.edu.utfpr.pb.pw44s.server.model.User;
import br.edu.utfpr.pb.pw44s.server.security.dto.AuthenticationResponse;
import br.edu.utfpr.pb.pw44s.server.security.dto.UserResponseDTO;
import br.edu.utfpr.pb.pw44s.server.service.AuthService;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.fasterxml.jackson.core.exc.StreamReadException;
import com.fasterxml.jackson.databind.DatabindException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.NoArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.security.core.GrantedAuthority;

@NoArgsConstructor
public class JWTAuthenticationFilter extends UsernamePasswordAuthenticationFilter {

    private static final Logger audit = LoggerFactory.getLogger("audit.auth");

    private AuthenticationManager authenticationManager;
    private AuthService authService;

    public JWTAuthenticationFilter(AuthenticationManager authenticationManager, AuthService authService) {
        this.authenticationManager = authenticationManager;
        this.authService = authService;
    }

    @Override
    public Authentication attemptAuthentication(HttpServletRequest request, 
                                                HttpServletResponse response) 
            throws AuthenticationException {
        try {
            User user = new User();
            User credentials = new User();
            if (request.getInputStream() != null && request.getInputStream().available() > 0) {
                credentials = new ObjectMapper().readValue(request.getInputStream(), User.class);
                user = (User) authService.loadUserByUsername(credentials.getUsername());
            }
            //Caso o usuário seja encontrado, o objeto authenticationManager encarrega-se de autenticá-lo.  
		    /* Como o authenticationManager foi configurado na classe WebSecurity e, foi informado o método  
			  de criptografia da senha, a senha informada durante a autenticação é criptografada e  
			  comparada com a senha armazenada no banco. Caso não esteja correta uma Exception será 
			  disparada Caso ocorra sucesso será chamado o método: successfulAuthentication dessa classe */
            return authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            credentials.getUsername(),
                            credentials.getPassword(),
                            user.getAuthorities()
                    )
            );
        } catch (StreamReadException e) {
            throw new RuntimeException(e);
        } catch (DatabindException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    protected void successfulAuthentication(HttpServletRequest request, HttpServletResponse response, FilterChain chain, Authentication authResult) throws IOException, ServletException {
        User user = (User) authService.loadUserByUsername(authResult.getName());
        List<String> roles = user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toList());
        // o método create() da classe JWT é utilizado para criação de um novo token JWT
        String token = JWT.create()
                .withSubject(authResult.getName())
                .withClaim("roles", roles)
                .withExpiresAt( new Date(System.currentTimeMillis()  + SecurityConstants.EXPIRATION_TIME) )
                .sign(Algorithm.HMAC512(SecurityConstants.SECRET));
        response.setContentType("application/json");
        response.getWriter().write(
                new ObjectMapper().writeValueAsString(
                        new AuthenticationResponse(token, new UserResponseDTO(user)))
        );
        audit.info("[RF02] login-ok username={} roles={}", authResult.getName(), roles);
    }

    @Override
    protected AuthenticationSuccessHandler getSuccessHandler() {
        return super.getSuccessHandler();
    }

    @Override
    protected void unsuccessfulAuthentication(HttpServletRequest request,
                                              HttpServletResponse response,
                                              AuthenticationException failed) throws IOException {
        int status;
        String message;
        String reason;
        if (failed instanceof DisabledException) {
            // RF01: conta inativa (aguardando ativacao pelo ADMIN).
            status = HttpStatus.FORBIDDEN.value();
            message = "Conta inativa. Aguarde um administrador ativar seu acesso.";
            reason = "disabled";
        } else {
            status = HttpStatus.UNAUTHORIZED.value();
            message = "Usuario ou senha invalidos.";
            reason = "bad-credentials";
        }
        audit.warn("[RF02] login-fail reason={} exception={}", reason, failed.getClass().getSimpleName());
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(
                String.format("{\"status\":%d,\"message\":\"%s\",\"url\":\"%s\"}",
                        status, message, request.getServletPath()));
    }
}