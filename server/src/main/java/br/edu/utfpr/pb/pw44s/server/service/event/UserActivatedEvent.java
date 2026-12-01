package br.edu.utfpr.pb.pw44s.server.service.event;

import br.edu.utfpr.pb.pw44s.server.model.User;
import lombok.Getter;

/**
 * Evento publicado quando um ADMIN ativa a conta de um usuario (RF13).
 * Consumido por um listener que dispara e-mail de boas-vindas.
 */
@Getter
public class UserActivatedEvent {

    private final User activatedUser;
    private final String activatedBy;

    public UserActivatedEvent(User activatedUser, String activatedBy) {
        this.activatedUser = activatedUser;
        this.activatedBy = activatedBy;
    }
}
