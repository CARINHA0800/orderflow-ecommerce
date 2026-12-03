package br.edu.orderflow.domain.model;

import br.edu.orderflow.domain.exception.DomainException;

public record Customer(String id, String name, String email, String cpf) {
    public Customer {
        if (id == null || id.isBlank()) {
            throw new DomainException("ID do cliente é obrigatório.");
        }
        if (name == null || name.isBlank()) {
            throw new DomainException("Nome do cliente é obrigatório.");
        }
        if (email == null || !email.contains("@")) {
            throw new DomainException("E-mail do cliente inválido.");
        }
        if (cpf == null || cpf.replaceAll("\\D", "").length() != 11) {
            throw new DomainException("CPF do cliente deve conter 11 dígitos.");
        }
        cpf = cpf.replaceAll("\\D", "");
    }
}
