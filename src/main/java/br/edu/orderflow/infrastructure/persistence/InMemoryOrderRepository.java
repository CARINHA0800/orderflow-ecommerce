package br.edu.orderflow.infrastructure.persistence;

import br.edu.orderflow.domain.model.Order;
import br.edu.orderflow.domain.repository.OrderRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementação thread-safe em memória do repositório de pedidos.
 * Nota de Análise Crítica: intencionalmente NÃO utiliza o padrão Singleton;
 * a instância única é gerenciada na raiz de composição (Main) e injetada via construtor.
 */
public class InMemoryOrderRepository implements OrderRepository {

    private final ConcurrentHashMap<String, Order> storage = new ConcurrentHashMap<>();

    @Override
    public Order save(Order order) {
        storage.put(order.getId(), order);
        return order;
    }

    @Override
    public Optional<Order> findById(String id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public List<Order> findAll() {
        List<Order> list = new ArrayList<>(storage.values());
        list.sort(Comparator.comparing(Order::getCreatedAt).reversed());
        return list;
    }
}
