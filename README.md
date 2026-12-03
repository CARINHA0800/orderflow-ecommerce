# OrderFlow — Sistema de Gestão e Checkout de Pedidos (Java 21)

Backend funcional em **Java 21 puro + API REST nativa** desenvolvido para demonstrar, de forma integrada, justificada e crítica, a aplicação de padrões de projeto das três categorias clássicas (GoF) em um domínio real de e-commerce:

- **Criacional — Builder:** `Order.Builder` (construção fluente com validação atômica de invariantes de domínio e imutabilidade dos itens).
- **Estrutural — Adapter:** `PaymentGateway` + `StripePaymentAdapter`, `MercadoPagoPaymentAdapter`, `PayPalPaymentAdapter` (isolamento do domínio frente a 3 SDKs externos incompatíveis para cobrança e estorno).
- **Comportamental — Strategy:** `ShippingStrategy` (PAC, SEDEX, Retirada em Loja) e `DiscountStrategy` (Sem desconto, Cupom Percentual com teto/mínimo, Desconto Progressivo por volume).

---

## Documentação e Entregáveis do Trabalho

- **Documentação Técnica, Diagramas UML, Justificativa (5 perguntas) e Análise Crítica:** [docs/DOCUMENTACAO_TECNICA.md](docs/DOCUMENTACAO_TECNICA.md)
- **Código-fonte UML (PlantUML):** [docs/uml/class-diagram.puml](docs/uml/class-diagram.puml)
- **Roteiro de Apresentação (30 minutos + guia da demo):** [docs/ROTEIRO_APRESENTACAO.md](docs/ROTEIRO_APRESENTACAO.md)

---

## Pré-requisitos

- **JDK 21+**
- **Apache Maven 3.9+**

---

## Como Compilar, Testar e Executar

### 1. Executar todos os testes automatizados (JUnit 5 — unitários + API HTTP real)
```powershell
mvn test
```

### 2. Iniciar o servidor REST + Painel Interativo de Demonstração
```powershell
mvn compile
java -cp target/classes br.edu.orderflow.Main
```
Acesse no navegador:
- **Painel Interativo:** `http://localhost:8080/`
- **Health Check:** `http://localhost:8080/api/health`
- **Catálogo:** `http://localhost:8080/api/catalog`

*(Opcional: informe outra porta como argumento, ex.: `java -cp target/classes br.edu.orderflow.Main 9090`)*

### 3. Executar a demonstração end-to-end direta no terminal (CLI)
```powershell
java -cp target/classes br.edu.orderflow.Main --demo
```

---

## Endpoints da API REST

| Método | Endpoint | Descrição | Padrão Exercitado |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/health` | Status da aplicação e padrões ativos | — |
| `GET` | `/api/catalog` | Produtos de exemplo, fretes, cupons e gateways | — |
| `POST` | `/api/orders/quote` | Simula cálculo de frete + desconto em tempo real | **Strategy** |
| `POST` | `/api/orders` | Cria e valida um pedido completo | **Builder + Strategy** |
| `GET` | `/api/orders` | Lista todos os pedidos criados | — |
| `GET` | `/api/orders/{id}` | Detalhes do pedido + histórico de eventos | — |
| `POST` | `/api/orders/{id}/pay` | Processa pagamento via Stripe, MercadoPago Pix ou PayPal | **Adapter** |
| `POST` | `/api/orders/{id}/ship` | Despacha um pedido pago com código de rastreio | — |
| `POST` | `/api/orders/{id}/cancel` | Cancela pedido (e estorna automaticamente se já pago) | **Adapter** |
