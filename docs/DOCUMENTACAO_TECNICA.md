# Documentação Técnica — OrderFlow (Sistema de Gestão e Checkout de Pedidos)

> **Objetivo:** Demonstrar, de forma funcional, justificada e crítica, a aplicação integrada de três padrões de projeto de categorias distintas — **Builder (Criacional)**, **Adapter (Estrutural)** e **Strategy (Comportamental)** — em um problema realista de backend em Java 21, evidenciando tanto **quando usar** quanto **quando NÃO usar** padrões.

---

## 1. Problema Real e Contexto de Negócio

O **OrderFlow** modela o núcleo transacional de checkout e gestão de pedidos de um e-commerce brasileiro. Em operações reais de comércio eletrônico, o ciclo de vida de um pedido enfrenta três desafios arquiteturais recorrentes que justificam abstrações específicas sem artificialismo:

1. **Construção complexa com invariantes de domínio:** Um pedido combina dados obrigatórios (cliente, endereço de entrega, itens, modalidade de frete) com opções condicionais (endereço de cobrança distinto, cupom promocional, embrulho para presente com taxa adicional, mensagem de presente válida *apenas* se houver embrulho, instruções de entrega). Criar pedidos por construtores extensos ou `setters` públicos produz objetos em estado inválido ou inconsistente.
2. **Regras voláteis de precificação e logística:** Políticas de frete (PAC com isenção acima de R$ 300, SEDEX expresso sensível a peso e região, retirada em loja) e políticas de desconto (cupons percentuais com mínimo e teto, desconto progressivo por volume de unidades) mudam com frequência comercial. Embutir essas fórmulas em cadeias `if/else` dentro do pedido viola o Princípio Aberto/Fechado (OCP).
3. **Heterogeneidade de gateways de pagamento externos:** O checkout precisa cobrar e estornar via provedores distintos (Stripe, MercadoPago/Pix, PayPal), cujos SDKs reais possuem contratos incompatíveis entre si: tipos monetários diferentes (`long` em centavos, `double` em reais, `String` formatada), parâmetros diferentes (token de cartão, CPF, e-mail) e códigos de retorno distintos (`boolean`, `"APROVADO"`, status HTTP `201`).

---

## 2. Arquitetura da Solução

O sistema utiliza **Arquitetura em Camadas com Inversão de Dependência (DIP)** em **Java 21 puro + API REST nativa (`com.sun.net.httpserver.HttpServer`)**, evitando a "mágica" oculta de frameworks para tornar cada padrão de projeto 100% explícito e auditável no código-fonte.

```
src/main/java/br/edu/orderflow/
├── domain/                  # Núcleo puro de regras de negócio (zero dependência de infra/HTTP)
│   ├── model/               # Order (+ Order.Builder), OrderItem, Customer, Address, Enums
│   ├── strategy/            # [STRATEGY] ShippingStrategy, DiscountStrategy e implementações
│   ├── gateway/             # [ADAPTER - Target] PaymentGateway, PaymentRequest/Result/RefundResult
│   ├── repository/          # Contrato OrderRepository
│   └── exception/           # Exceções semânticas de domínio
├── application/             # Casos de uso e orquestração (OrderService, CreateOrderCommand, QuotePreview)
├── infrastructure/          # Detalhes técnicos e integrações externas
│   ├── payment/external/    # [ADAPTER - Adaptees] StripeSdkClient, MercadoPagoSdkClient, PayPalSdkClient
│   ├── payment/adapter/     # [ADAPTER - Concrete] StripePaymentAdapter, MercadoPagoPaymentAdapter, PayPalPaymentAdapter
│   └── persistence/         # InMemoryOrderRepository (thread-safe)
├── presentation/http/       # Camada REST (OrderHttpServer, OrderController, JsonUtil)
└── Main.java                # Composition Root (injeção explícita de dependências + modo --demo)
```

### Fluxo de Dependências
- `presentation` → `application` → `domain`
- `infrastructure` → `domain` (implementa interfaces definidas no domínio: `PaymentGateway` e `OrderRepository`)
- `domain` não depende de nenhuma outra camada.

---

## 3. Modelagem UML

### 3.1 Diagrama de Classes (com identificação explícita dos padrões)

> O código-fonte PlantUML equivalente está disponível em [class-diagram.puml](uml/class-diagram.puml) para exportação em PNG/SVG.

```mermaid
classDiagram
    direction TB

    namespace Camada_Aplicacao {
        class OrderService {
            -OrderRepository orderRepository
            -Map~ShippingType, ShippingStrategy~ shippingStrategies
            -Map~String, DiscountStrategy~ discountStrategies
            -Map~PaymentMethod, PaymentGateway~ paymentGateways
            +simulateQuote(...) QuotePreview
            +createOrder(CreateOrderCommand) Order
            +payOrder(String, PaymentMethod, String) PaymentResult
            +shipOrder(String) Order
            +cancelOrder(String, String) Order
        }
    }

    namespace Padrao_Criacional_Builder {
        class Order {
            -String id
            -Customer customer
            -Address shippingAddress
            -List~OrderItem~ items
            -ShippingQuote shippingQuote
            -DiscountQuote discountQuote
            -BigDecimal totalAmount
            -OrderStatus status
            +builder() OrderBuilder
            +markAsPaid(...) void
            +markPaymentFailed(...) void
            +markAsShipped(String) void
            +cancel(String, String) void
        }

        class OrderBuilder {
            <<Criacional: Builder>>
            +customer(Customer) OrderBuilder
            +shippingAddress(Address) OrderBuilder
            +addItem(OrderItem) OrderBuilder
            +shippingStrategy(ShippingStrategy) OrderBuilder
            +discountStrategy(DiscountStrategy, String) OrderBuilder
            +withGiftWrap(String) OrderBuilder
            +deliveryNotes(String) OrderBuilder
            +build() Order
        }
    }

    namespace Padrao_Comportamental_Strategy {
        class ShippingStrategy {
            <<Comportamental: Strategy>>
            +type() ShippingType
            +calculate(items, destination, subtotal) ShippingQuote
        }
        class PacShippingStrategy {
            +calculate(...) ShippingQuote
        }
        class SedexShippingStrategy {
            +calculate(...) ShippingQuote
        }
        class StorePickupStrategy {
            +calculate(...) ShippingQuote
        }

        class DiscountStrategy {
            <<Comportamental: Strategy>>
            +calculateDiscount(subtotal, items) DiscountQuote
        }
        class NoDiscountStrategy {
            +calculateDiscount(...) DiscountQuote
        }
        class PercentageCouponStrategy {
            +calculateDiscount(...) DiscountQuote
        }
        class ProgressiveVolumeDiscountStrategy {
            +calculateDiscount(...) DiscountQuote
        }
    }

    namespace Padrao_Estrutural_Adapter {
        class PaymentGateway {
            <<Estrutural: Target>>
            +providerName() String
            +charge(PaymentRequest) PaymentResult
            +refund(String, BigDecimal) RefundResult
        }
        class StripePaymentAdapter {
            <<Estrutural: Adapter>>
            -StripeSdkClient stripeSdk
            +charge(PaymentRequest) PaymentResult
            +refund(String, BigDecimal) RefundResult
        }
        class MercadoPagoPaymentAdapter {
            <<Estrutural: Adapter>>
            -MercadoPagoSdkClient mercadoPagoSdk
            +charge(PaymentRequest) PaymentResult
            +refund(String, BigDecimal) RefundResult
        }
        class PayPalPaymentAdapter {
            <<Estrutural: Adapter>>
            -PayPalSdkClient payPalSdk
            +charge(PaymentRequest) PaymentResult
            +refund(String, BigDecimal) RefundResult
        }

        class StripeSdkClient {
            <<Adaptee Externo>>
            +createCharge(token, amountInCents, currency, key) StripeChargeResponse
            +createRefund(chargeId, amountInCents) StripeRefundResponse
        }
        class MercadoPagoSdkClient {
            <<Adaptee Externo>>
            +executarCobrancaPix(valorReais, cpf, ref) MpPagamentoRetorno
            +solicitarDevolucaoPix(codigo, valorReais) MpEstornoRetorno
        }
        class PayPalSdkClient {
            <<Adaptee Externo>>
            +captureOrder(formattedAmount, currency, email, ref) PayPalTransaction
            +refundCapture(txId, formattedAmount, currency) PayPalTransaction
        }
    }

    OrderBuilder ..> Order : cria e valida
    OrderBuilder --> ShippingStrategy : usa no cálculo
    OrderBuilder --> DiscountStrategy : usa no cálculo

    OrderService ..> OrderBuilder : orquestra construção
    OrderService --> ShippingStrategy : seleciona em runtime
    OrderService --> DiscountStrategy : seleciona em runtime
    OrderService --> PaymentGateway : cobra e estorna

    ShippingStrategy <|.. PacShippingStrategy
    ShippingStrategy <|.. SedexShippingStrategy
    ShippingStrategy <|.. StorePickupStrategy

    DiscountStrategy <|.. NoDiscountStrategy
    DiscountStrategy <|.. PercentageCouponStrategy
    DiscountStrategy <|.. ProgressiveVolumeDiscountStrategy

    PaymentGateway <|.. StripePaymentAdapter
    PaymentGateway <|.. MercadoPagoPaymentAdapter
    PaymentGateway <|.. PayPalPaymentAdapter

    StripePaymentAdapter --> StripeSdkClient : adapta
    MercadoPagoPaymentAdapter --> MercadoPagoSdkClient : adapta
    PayPalPaymentAdapter --> PayPalSdkClient : adapta
```

### 3.2 Explicação da Estrutura e Integração entre os Padrões

Os três padrões não existem como ilhas isoladas; eles cooperam no mesmo fluxo de negócio:
1. Em `OrderService.createOrder(...)`, o serviço resolve dinamicamente a **Strategy** de frete e a **Strategy** de desconto conforme os parâmetros da requisição.
2. Essas estratégias são fornecidas ao **Builder** (`Order.builder()`), que valida todas as invariantes (itens não vazios, relação condicional `giftWrap`/`giftMessage`, endereço e cliente válidos) e calcula o valor total de forma atômica no `build()`.
3. No checkout (`payOrder`) e no cancelamento com estorno (`cancelOrder`), o `OrderService` aciona o **Adapter** correspondente via interface uniforme `PaymentGateway`, sem nunca conhecer `StripeSdkClient`, `MercadoPagoSdkClient` ou `PayPalSdkClient`.

```mermaid
sequenceDiagram
    actor Cliente
    participant API as OrderController
    participant SVC as OrderService
    participant STR as Shipping/Discount Strategy
    participant BLD as Order.Builder
    participant ADP as PaymentGateway (Adapter)
    participant SDK as External SDK (Adaptee)

    Cliente->>API: POST /api/orders
    API->>SVC: createOrder(cmd)
    SVC->>BLD: builder().customer()...shippingStrategy()...build()
    BLD->>STR: calculate() / calculateDiscount()
    STR-->>BLD: ShippingQuote / DiscountQuote
    BLD-->>SVC: Order (validado e consistente)
    SVC-->>API: Order (CREATED)
    API-->>Cliente: 201 Created

    Cliente->>API: POST /api/orders/{id}/pay
    API->>SVC: payOrder(id, method, credential)
    SVC->>ADP: charge(PaymentRequest)
    ADP->>SDK: método incompatível (ex: createCharge em centavos)
    SDK-->>ADP: resposta proprietária
    ADP-->>SVC: PaymentResult padronizado
    SVC-->>API: Order (PAID) + PaymentResult
    API-->>Cliente: 200 OK
```

---

## 4. Justificativa Técnica (Análise dos 5 Pontos Obrigatórios)

### 4.1 Padrão Criacional — Builder (`Order.Builder`)

| Pergunta | Resposta Técnica Fundamentada |
| :--- | :--- |
| **1. Qual problema resolve?** | A construção de um agregado `Order` com 9+ parâmetros (obrigatórios + opcionais + condicionais) que exige validação cruzada de invariantes (ex.: não permitir mensagem de presente se `giftWrap == false`; exigir pelo menos 1 item; calcular subtotal, desconto, frete e total de forma atômica) e imutabilidade dos itens após criado. |
| **2. Por que foi escolhido?** | Permite construção passo a passo legível (API fluente), mantém o construtor de `Order` privado (impedindo instâncias corrompidas) e centraliza todas as invariantes em um único ponto (`build()`). Além disso, combina naturalmente com a injeção de `ShippingStrategy` e `DiscountStrategy` no momento da montagem. |
| **3. Qual alternativa existia?** | (a) **Construtores telescópicos** (várias sobrecargas com 6 a 12 parâmetros); (b) **JavaBean com `setters` públicos** (`new Order(); o.setItems(...); o.setGiftWrap(...)`); (c) **Static Factory Methods** (`Order.createWithGift(...)`, `Order.createStandard(...)`). |
| **4. O que aconteceria sem ele?** | Com construtores telescópicos, chamadas como `new Order(c, a1, null, items, pac, noDisc, true, "Oi", null, null)` tornam-se ilegíveis e propensas a troca silenciosa de argumentos do mesmo tipo (`String`/`Address`). Com `setters`, um `Order` poderia existir em memória sem itens, sem frete calculado ou com total defasado após alterar um campo. Com Static Factories, haveria explosão combinatória de métodos para cada combinação de opcionais. |
| **5. Impacto na manutenção e evolução?** | **Positivo:** novos atributos opcionais (ex.: `insuranceEnabled`, `scheduledDeliveryDate`) são adicionados como novos métodos no `Builder` sem quebrar nenhum chamador existente ou teste antigo. **Custo:** exige manter os campos espelhados entre `Order` e `Order.Builder`. |

---

### 4.2 Padrão Estrutural — Adapter (`PaymentGateway` + `StripePaymentAdapter`, `MercadoPagoPaymentAdapter`, `PayPalPaymentAdapter`)

| Pergunta | Resposta Técnica Fundamentada |
| :--- | :--- |
| **1. Qual problema resolve?** | O desacoplamento entre o domínio de checkout do `OrderFlow` e os contratos heterogêneos de SDKs externos de pagamento (Stripe espera centavos em `long` e token `tok_`; MercadoPago espera `double` em reais, CPF e retorna string `"APROVADO"`; PayPal espera `String` formatada com ponto decimal e retorna status numérico `201`). |
| **2. Por que foi escolhido?** | O Adapter (na variante **Object Adapter**, por composição) permite converter a interface incompatível de bibliotecas de terceiros (que não controlamos e não podemos modificar) para um contrato de domínio limpo e estável (`PaymentGateway`: `charge` e `refund`), atendendo diretamente ao **DIP** (Inversão de Dependência) e **OCP**. |
| **3. Qual alternativa existia?** | (a) **Chamada direta com `switch/if-else`** dentro de `OrderService` importando os 3 SDKs; (b) **Facade única** encapsulando os 3 SDKs em uma classe `PaymentFacade` com `switch` interno; (c) **Class Adapter** (herança múltipla — inviável em Java para múltiplas classes concretas). |
| **4. O que aconteceria sem ele?** | `OrderService` passaria a depender diretamente de `StripeChargeResponse`, `MpPagamentoRetorno` e `PayPalTransaction`, misturando lógica de conversão de centavos, formatação de `Locale.US` e códigos HTTP com regras de negócio do pedido. Qualquer mudança de versão na API do Stripe quebraria a camada de aplicação e os testes de checkout. |
| **5. Impacto na manutenção e evolução?** | **Positivo:** adicionar um novo gateway (ex.: PagSeguro ou Asaas) exige apenas criar `PagSeguroPaymentAdapter implements PaymentGateway` e registrá-lo em `Main`, sem alterar uma única linha de `OrderService` ou `Order`. Também facilita testar o checkout com fakes/mocks de `PaymentGateway`. **Custo:** uma classe adaptadora adicional por provedor integrado. |

---

### 4.3 Padrão Comportamental — Strategy (`ShippingStrategy` e `DiscountStrategy`)

| Pergunta | Resposta Técnica Fundamentada |
| :--- | :--- |
| **1. Qual problema resolve?** | A variação frequente e independente de algoritmos de cálculo de frete (PAC com regra de frete grátis, SEDEX com multiplicador regional e prazo reduzido, Retirada em Loja) e de descontos (nenhum, cupom percentual com teto e mínimo, desconto progressivo por faixas de volume). |
| **2. Por que foi escolhido?** | Isola cada regra de negócio em sua própria classe pequena, coesa e testável isoladamente, permitindo selecionar e trocar a política em tempo de execução (tanto na simulação `/api/orders/quote` quanto na criação real `/api/orders`), sem alterar `Order` nem `OrderService`. |
| **3. Qual alternativa existia?** | (a) **Condicionais `switch/if-else`** em `Order` ou `OrderService` baseados em `ShippingType` e código do cupom; (b) **Herança de `Order`** (`PacOrder`, `SedexOrder`, `CouponOrder`); (c) **Enum com métodos abstratos** em `ShippingType`. |
| **4. O que aconteceria sem ele?** | Um `switch` centralizado cresceria a cada nova campanha de marketing ou transportadora (ex.: Jadlog, Entrega Mesmo Dia, Cupom Primeira Compra), concentrando múltiplas razões para mudar (violação do SRP e OCP). Já herança em `Order` causaria explosão combinatória de subclasses (`SedexWithVolumeDiscountOrder`, `PacWithCouponOrder`, etc.). E colocar lógica pesada em `enum` dificulta injeção de parâmetros configuráveis (como os parâmetros de cada cupom `WELCOME10` vs `BLACK20` em `PercentageCouponStrategy`). |
| **5. Impacto na manutenção e evolução?** | **Positivo:** novas regras de frete ou promoções são adicionadas por extensão (nova classe + registro no mapa), e cada algoritmo é testado unitariamente em milissegundos (ver `StrategyTest`). **Custo:** aumenta o número de classes/interfaces no pacote `domain.strategy` e exige um mecanismo de seleção (neste projeto, um `Map` injetado na raiz de composição). |

---

## 5. Análise Crítica Obrigatória

> **Princípio orientador:** Padrões de projeto são ferramentas de gerenciamento de variação e acoplamento — **não** um selo de qualidade automático. Usá-los onde não há variação real ou dor arquitetural é *over-engineering*.

### 5.1 Onde NÃO usamos padrões (decisões conscientes)

1. **NÃO usamos Singleton** (para `InMemoryOrderRepository` ou `OrderService`):
   - *Por quê?* Embora precisemos de apenas uma instância do repositório na aplicação em execução, o padrão Singleton clássico (`getInstance()` estático) introduz estado global oculto, acopla consumidores à classe concreta e contamina testes automatizados (um teste altera o estado visto pelo próximo).
   - *Solução superior adotada:* **Injeção de Dependência explícita via construtor** na raiz de composição (`Main.createApplicationService()`). Assim cada teste cria seu próprio `OrderService` isolado com repositório limpo.

2. **NÃO usamos Builder nem Factory para Value Objects simples (`Customer`, `Address`, `OrderItem`, `OrderEvent`):**
   - *Por quê?* Essas estruturas possuem poucos campos obrigatórios e sem combinações opcionais complexas. Criar `CustomerBuilder` ou `AddressFactory` adicionaria boilerplate sem ganho real.
   - *Solução superior adotada:* **`record` do Java 21** com construtor compacto validando invariantes locais (CPF de 11 dígitos, CEP de 8 dígitos, quantidade > 0).

3. **NÃO usamos Observer (nem Event Bus) para histórico e notificações neste estágio:**
   - *Por quê?* Atualmente, quando um pedido muda de status, há apenas o registro síncrono da timeline interna (`List<OrderEvent>`). Criar interfaces `OrderObserver`, `OrderSubject`, `AuditLogObserver` apenas para 1 consumidor seria **generalização especulativa (violação de YAGNI)**.
   - *Quando passaria a fazer sentido?* No momento em que múltiplos efeitos colaterais independentes precisassem reagir à mudança de status (ex.: envio de e-mail, baixa de estoque, emissão de nota fiscal, webhook para ERP).

4. **NÃO usamos Decorator para Embrulho de Presente (`giftWrap`):**
   - *Por quê?* Em exemplos didáticos artificiais, costuma-se forçar um `GiftWrapOrderDecorator`. No nosso problema real, embrulho para presente é um único atributo opcional com uma regra de negócio associada à mensagem de presente, não uma cadeia recursiva arbitrária de adicionais empilháveis. Um `boolean` validado pelo `Order.Builder` é drasticamente mais simples, claro e serializável.

### 5.2 Complexidade Introduzida pelo Próprio Projeto

Mesmo escolhendo apenas 3 padrões bem justificados, é preciso reconhecer honestamente o custo que eles trouxeram:
- **Mais arquivos e indireção:** Em vez de 3 ou 4 classes simples, o sistema possui ~40 arquivos distribuídos em 4 camadas. Um desenvolvedor iniciante precisa navegar por `OrderController` → `OrderService` → `PaymentGateway` → `StripePaymentAdapter` → `StripeSdkClient` para rastrear uma cobrança.
- **Duplicação estrutural no `Builder`:** Os campos de `Order` são declarados tanto em `Order` quanto em `Order.Builder`.
- **Resolução de estratégias/adapters na composição (`Main`):** É necessário manter mapas de registro (`shippingStrategies`, `discountStrategies`, `paymentGateways`) sincronizados com os enums/cupons disponíveis.

### 5.3 Tabela de Trade-offs

| Decisão Arquitetural | Benefício Ganho | Custo / Trade-off Assumido | Veredito no Contexto do OrderFlow |
| :--- | :--- | :--- | :--- |
| **Builder em `Order`** | Invariantes garantidas, imutabilidade dos itens, legibilidade alta | Mais código de declaração (`Order` + `Order.Builder`) | **Compensa muito**, pois `Order` tem validações cruzadas e vários opcionais |
| **Adapter nos Gateways** | Domínio 100% blindado de SDKs externos; troca/adição sem risco | Uma classe tradutora extra por provedor | **Essencial**, pois integrações de pagamento são o ponto mais frágil de um e-commerce |
| **Strategy em Frete/Desconto** | Extensibilidade (OCP) e testes isolados por política comercial | Mais classes pequenas + necessidade de registro em `Map` | **Compensa**, pois frete e promoções mudam constantemente |
| **Sem Singleton (DI manual)** | Testes 100% isolados e zero estado global | Exige wiring explícito em `Main` | **Compensa amplamente** |
| **Sem Spring / Frameworks** | Padrões 100% transparentes e startup em < 0,5s | Exigiu implementar roteamento HTTP e `JsonUtil` manualmente | **Ideal para o objetivo pedagógico**; em produção real, usaria framework consolidado para HTTP/JSON mantendo o domínio intacto |
