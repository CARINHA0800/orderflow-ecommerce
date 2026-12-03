package br.edu.orderflow;

import br.edu.orderflow.domain.exception.DomainException;
import br.edu.orderflow.domain.model.Address;
import br.edu.orderflow.domain.model.OrderItem;
import br.edu.orderflow.domain.model.Region;
import br.edu.orderflow.domain.strategy.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StrategyTest {

    private final Address spAddress = new Address("Av. Paulista, 100", "São Paulo", "SP", "01310100", Region.SUDESTE);
    private final Address peAddress = new Address("Rua Boa Viagem, 50", "Recife", "PE", "51020000", Region.NORDESTE);

    @Test
    void pacDeveConcederFreteGratisAcimaDe300() {
        ShippingStrategy pac = new PacShippingStrategy();
        List<OrderItem> items = List.of(new OrderItem("P1", "Monitor", new BigDecimal("350.00"), 1, new BigDecimal("2.0")));

        ShippingQuote quote = pac.calculate(items, peAddress, new BigDecimal("350.00"));
        assertEquals(new BigDecimal("0.00"), quote.cost());
        assertEquals(8, quote.estimatedBusinessDays());
    }

    @Test
    void pacDeveCobrarFreteComPesoERegiaoAbaixoDe300() {
        ShippingStrategy pac = new PacShippingStrategy();
        List<OrderItem> items = List.of(new OrderItem("P1", "Livro", new BigDecimal("100.00"), 2, new BigDecimal("1.0")));

        // (15.00 + 2kg * 4.50) * 1.50 (Nordeste) = 24.00 * 1.50 = 36.00
        ShippingQuote quote = pac.calculate(items, peAddress, new BigDecimal("200.00"));
        assertEquals(new BigDecimal("36.00"), quote.cost());
    }

    @Test
    void sedexDeveSerMaisRapidoECobrarMesmoAcimaDe300() {
        ShippingStrategy sedex = new SedexShippingStrategy();
        List<OrderItem> items = List.of(new OrderItem("P1", "Teclado", new BigDecimal("500.00"), 1, new BigDecimal("1.0")));

        // (29.90 + 1kg * 9.50) * 1.00 = 39.40
        ShippingQuote quote = sedex.calculate(items, spAddress, new BigDecimal("500.00"));
        assertEquals(new BigDecimal("39.40"), quote.cost());
        assertEquals(1, quote.estimatedBusinessDays());
    }

    @Test
    void retiradaEmLojaDeveTerCustoZero() {
        ShippingStrategy pickup = new StorePickupStrategy();
        List<OrderItem> items = List.of(new OrderItem("P1", "Mouse", new BigDecimal("80.00"), 1, new BigDecimal("0.2")));

        ShippingQuote quote = pickup.calculate(items, spAddress, new BigDecimal("80.00"));
        assertEquals(new BigDecimal("0.00"), quote.cost());
        assertEquals(1, quote.estimatedBusinessDays());
    }

    @Test
    void cupomPercentualDeveRespeitarTetoEMinimo() {
        DiscountStrategy coupon = new PercentageCouponStrategy("WELCOME10", new BigDecimal("0.10"), new BigDecimal("100.00"), new BigDecimal("80.00"));
        List<OrderItem> items = List.of(new OrderItem("P1", "Notebook", new BigDecimal("2000.00"), 1, new BigDecimal("2.0")));

        // 10% de 2000 = 200, mas teto = 80
        DiscountQuote quote = coupon.calculateDiscount(new BigDecimal("2000.00"), items);
        assertEquals(new BigDecimal("80.00"), quote.amount());

        assertThrows(DomainException.class, () ->
                coupon.calculateDiscount(new BigDecimal("50.00"), items)
        );
    }

    @Test
    void descontoProgressivoDeveAplicarFaixasPorQuantidadeTotal() {
        DiscountStrategy volume = new ProgressiveVolumeDiscountStrategy();
        List<OrderItem> fiveUnits = List.of(new OrderItem("P1", "Cabo", new BigDecimal("100.00"), 5, new BigDecimal("0.1")));

        // 5 unidades -> 10% de 500 = 50.00
        DiscountQuote quote = volume.calculateDiscount(new BigDecimal("500.00"), fiveUnits);
        assertEquals(new BigDecimal("50.00"), quote.amount());
    }
}
