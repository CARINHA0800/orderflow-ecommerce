package br.edu.orderflow.domain.model;

import br.edu.orderflow.domain.exception.DomainException;

public record Address(String street, String city, String state, String zipCode, Region region) {
    public Address {
        if (street == null || street.isBlank()) {
            throw new DomainException("Rua do endereço é obrigatória.");
        }
        if (city == null || city.isBlank()) {
            throw new DomainException("Cidade é obrigatória.");
        }
        if (state == null || state.trim().length() != 2) {
            throw new DomainException("UF deve conter 2 caracteres.");
        }
        if (zipCode == null || zipCode.replaceAll("\\D", "").length() != 8) {
            throw new DomainException("CEP deve conter 8 dígitos.");
        }
        if (region == null) {
            throw new DomainException("Região de entrega é obrigatória.");
        }
        state = state.trim().toUpperCase();
        zipCode = zipCode.replaceAll("\\D", "");
    }
}
