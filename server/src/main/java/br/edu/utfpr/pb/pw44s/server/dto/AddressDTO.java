package br.edu.utfpr.pb.pw44s.server.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AddressDTO {
    private Long id;

    @NotBlank(message = "A cidade e obrigatoria.")
    @Size(max = 100, message = "Cidade deve ter no maximo 100 caracteres.")
    private String city;

    @NotBlank(message = "O logradouro e obrigatorio.")
    @Size(max = 200, message = "Logradouro deve ter no maximo 200 caracteres.")
    private String street;

    @NotBlank(message = "O CEP e obrigatorio.")
    @Size(max = 10, message = "CEP deve ter no maximo 10 caracteres.")
    private String CEP;
}
