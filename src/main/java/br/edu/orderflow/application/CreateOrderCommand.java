package br.edu.orderflow.application;

import br.edu.orderflow.domain.model.Address;
import br.edu.orderflow.domain.model.Customer;
import br.edu.orderflow.domain.model.OrderItem;
import br.edu.orderflow.domain.model.ShippingType;

import java.util.List;

public record CreateOrderCommand(
        Customer customer,
        Address shippingAddress,
        Address billingAddress,
        List<OrderItem> items,
        ShippingType shippingType,
        String couponCode,
        boolean giftWrap,
        String giftMessage,
        String deliveryNotes
) {
}
