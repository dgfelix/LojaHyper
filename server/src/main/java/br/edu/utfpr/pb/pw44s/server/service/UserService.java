package br.edu.utfpr.pb.pw44s.server.service;

import br.edu.utfpr.pb.pw44s.server.model.Role;
import br.edu.utfpr.pb.pw44s.server.model.User;
import br.edu.utfpr.pb.pw44s.server.repository.UserRepository;
import br.edu.utfpr.pb.pw44s.server.repository.UserSpecifications;
import br.edu.utfpr.pb.pw44s.server.service.event.UserActivatedEvent;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class UserService implements IUserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private static final Logger audit = LoggerFactory.getLogger("audit.auth");
    private static final long ACTIVATION_TOKEN_VALIDITY_HOURS = 24;

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder bCryptPasswordEncoder;
    private final ApplicationEventPublisher eventPublisher;

    public UserService(UserRepository userRepository,
                       ApplicationEventPublisher eventPublisher) {
        this.userRepository = userRepository;
        this.bCryptPasswordEncoder = new BCryptPasswordEncoder();
        this.eventPublisher = eventPublisher;
    }

    public User save(User user) {
        user.setPassword(bCryptPasswordEncoder.encode(user.getPassword()));
        // Autocadastro (RF01): usuario nasce inativo, sem perfis e com token de ativacao.
        user.setActive(false);
        if (user.getRoles() == null) {
            user.setRoles(new HashSet<>());
        } else {
            user.getRoles().clear();
        }
        user.setActivationToken(UUID.randomUUID().toString());
        user.setActivationTokenExpiresAt(LocalDateTime.now().plusHours(ACTIVATION_TOKEN_VALIDITY_HOURS));
        User saved = userRepository.save(user);
        // Enquanto o envio de e-mail (RF09) nao estiver pronto, logamos o token
        // para permitir validar o fluxo manualmente.
        audit.info("[RF01] cadastro id={} username={} token={} validade={}",
                saved.getId(), saved.getUsername(), saved.getActivationToken(),
                saved.getActivationTokenExpiresAt());
        return saved;
    }

    public boolean activate(String token) {
        return userRepository.findByActivationToken(token)
                .filter(u -> u.getActivationTokenExpiresAt() != null
                        && u.getActivationTokenExpiresAt().isAfter(LocalDateTime.now()))
                .map(u -> {
                    u.setActive(true);
                    u.setActivationToken(null);
                    u.setActivationTokenExpiresAt(null);
                    userRepository.save(u);
                    audit.info("[RF01] ativacao id={} username={}", u.getId(), u.getUsername());
                    return true;
                })
                .orElse(false);
    }

    public List<User> findAll() {
        return userRepository.findAll();
    }

    /** RF03: listagem paginada com filtros opcionais (search, active). */
    public Page<User> findAllAdmin(String search, Boolean active, Pageable pageable) {
        Specification<User> spec = Specification
                .allOf(UserSpecifications.bySearch(search), UserSpecifications.byActive(active));
        return userRepository.findAll(spec, pageable);
    }

    /** RF03: ativa/desativa um usuario (somente ADMIN). */
    @Transactional
    public User setActive(Long id, boolean active) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Usuario nao encontrado: " + id));
        boolean previouslyActive = user.isActive();
        user.setActive(active);
        User saved = userRepository.save(user);
        audit.info("[RF03] set-active id={} username={} active={}",
                saved.getId(), saved.getUsername(), active);

        // RF13: ao ativar um usuario que estava inativo, publica evento para
        // disparar e-mail de boas-vindas assincrono (consumido apos commit).
        if (active && !previouslyActive) {
            String actor = resolveActor();
            eventPublisher.publishEvent(new UserActivatedEvent(saved, actor));
        }
        return saved;
    }

    private String resolveActor() {
        SecurityContext ctx = SecurityContextHolder.getContext();
        if (ctx.getAuthentication() != null && ctx.getAuthentication().getName() != null) {
            return ctx.getAuthentication().getName();
        }
        return "system";
    }

    /**
     * RF03: atualiza os perfis do usuario (somente ADMIN).
     * Regra defensiva: nao pode remover o ultimo ROLE_ADMIN do sistema.
     */
    public User setRoles(Long id, Set<Role> newRoles) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Usuario nao encontrado: " + id));
        Set<Role> safeRoles = newRoles == null ? new HashSet<>() : new HashSet<>(newRoles);

        boolean currentlyAdmin = user.getRoles() != null && user.getRoles().contains(Role.ROLE_ADMIN);
        boolean willStayAdmin  = safeRoles.contains(Role.ROLE_ADMIN);
        if (currentlyAdmin && !willStayAdmin) {
            long otherActiveAdmins = userRepository.findAll().stream()
                    .filter(u -> !u.getId().equals(id))
                    .filter(User::isActive)
                    .filter(u -> u.getRoles() != null && u.getRoles().contains(Role.ROLE_ADMIN))
                    .count();
            if (otherActiveAdmins == 0) {
                throw new IllegalStateException(
                        "Nao e possivel remover ROLE_ADMIN: este e o unico administrador ativo.");
            }
        }

        user.setRoles(safeRoles);
        User saved = userRepository.save(user);
        audit.info("[RF03] set-roles id={} username={} roles={}",
                saved.getId(), saved.getUsername(), safeRoles);
        return saved;
    }
}
