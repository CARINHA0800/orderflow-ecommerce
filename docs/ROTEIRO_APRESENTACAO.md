# Roteiro de Apresentação (30 Minutos) — OrderFlow

> Este roteiro foi estruturado exatamente nos blocos exigidos pela avaliação, garantindo foco na **justificativa técnica**, **demonstração funcional real** e **análise crítica**.

---

## Bloco 1: Problema e Contexto (00:00 – 05:00 | 5 min)

### Pontos-chave para falar
1. **Contexto real:** Apresente o **OrderFlow**, um backend de gestão e checkout de pedidos de e-commerce em Java 21.
2. **Por que este domínio tem complexidade real (não artificial):**
   - Pedidos têm múltiplos dados obrigatórios, opcionais e regras cruzadas (ex.: mensagem de presente só vale se o embrulho estiver ativo; total depende de itens + desconto + frete + embrulho).
   - Regras comerciais de frete (PAC, SEDEX, Retirada) e desconto (cupons com teto/mínimo, desconto progressivo por volume) mudam constantemente.
   - Gateways de pagamento externos (Stripe, MercadoPago/Pix, PayPal) têm SDKs completamente incompatíveis entre si (centavos em `long`, reais em `double`, `String` formatada, retornos diferentes).
3. **Tese da apresentação:** *"Não escolhemos 3 padrões primeiro e inventamos um problema depois; partimos das 3 dores arquiteturais reais do checkout e escolhemos os padrões adequados — e, igualmente importante, decidimos onde NÃO usar padrões."*

---

## Bloco 2: Arquitetura da Solução (05:00 – 10:00 | 5 min)

### Pontos-chave para mostrar
1. Abra a estrutura de pacotes (`domain`, `application`, `infrastructure`, `presentation`, `Main`).
2. Destaque a **Inversão de Dependência (DIP)**:
   - O `domain` não importa nada de `infrastructure` nem de `presentation`.
   - `PaymentGateway` e `OrderRepository` são interfaces definidas no `domain`, implementadas na `infrastructure`.
3. Explique por que escolheu **Java 21 puro + `HttpServer` nativo**:
   - Elimina abstrações ocultas de frameworks (Spring/JPA) e deixa o uso dos padrões 100% explícito e verificável em código real.
4. Mostre rapidamente o `Main.java` como **Composition Root** (injeção por construtor, sem Singletons globais).

---

## Bloco 3: Demonstração ao Vivo do Sistema (10:00 – 17:00 | 7 min)

### Preparação antes de começar
No terminal, na pasta do projeto:
```powershell
mvn test
mvn compile exec:java # ou: java -cp target/classes br.edu.orderflow.Main
```
*(Alternativa rápida já compilada: `java -cp target/classes br.edu.orderflow.Main` — sobe em menos de 1 segundo em `http://localhost:8080`!)*

### Passo a passo da demonstração (ordem de alto impacto)
1. **Mostrar os testes automatizados rodando (`mvn test`):**
   - Evidencia 16 testes unitários e de integração HTTP reais passando (`0 failures`).
2. **Abrir `http://localhost:8080/` no navegador:**
   - **Demo 1 — Strategy em ação:** Selecione 1 Teclado (R$ 489,90), região `NORDESTE`, frete `PAC`, clique em **Simular Orçamento** → mostre **Frete Grátis** (regra >= R$ 300). Troque para `SEDEX` → mostre o recálculo imediato com peso + multiplicador regional (`1.5x`). Troque o desconto para `BLACK20` e depois para `VOLUME` (aumentando quantidade para 5 unidades) → prove a troca dinâmica de estratégias.
   - **Demo 2 — Builder protegendo invariantes:** Desmarque "Embrulho para presente", mas digite uma mensagem no campo "Mensagem de presente" e clique em **Criar Pedido** → mostre o sistema bloqueando com HTTP `400` pela validação atômica do `Order.Builder`. Em seguida marque o embrulho e crie o pedido com sucesso (`201 Created`).
   - **Demo 3 — Adapter de Pagamento (Sucesso + Recusa + Estorno):**
     - No pedido criado, tente pagar via **Stripe** usando o token `tok_declined` → mostre o Adapter traduzindo a recusa (`card_declined`) e o status indo para `PAYMENT_FAILED`.
     - Tente novamente com `tok_visa_4242` (ou troque o gateway para **MercadoPago Pix** / **PayPal**) → pagamento aprovado (`PAID`), mostrando o ID de transação específico (`ch_...`, `MP-PIX-...`, `PAYID-...`).
     - Clique em **Cancelar + Estornar (Adapter)** em um pedido pago → mostre o estorno automático acionando o mesmo Adapter sem o `OrderService` saber qual SDK foi usado!

### Comandos `curl` de backup (caso queira demonstrar a API REST no terminal)
```powershell
# Health check
curl.exe http://localhost:8080/api/health

# Criar pedido via API REST
curl.exe -X POST http://localhost:8080/api/orders -H "Content-Type: application/json" -d "{\"customer\":{\"id\":\"C1\",\"name\":\"Marina\",\"email\":\"marina@email.com\",\"cpf\":\"12345678901\"},\"shippingAddress\":{\"street\":\"Av Paulista, 100\",\"city\":\"Sao Paulo\",\"state\":\"SP\",\"zipCode\":\"01310100\",\"region\":\"SUDESTE\"},\"items\":[{\"productId\":\"PRD-01\",\"name\":\"Teclado\",\"unitPrice\":489.90,\"quantity\":1,\"weightKg\":0.85}],\"shippingType\":\"SEDEX\",\"couponCode\":\"BLACK20\",\"giftWrap\":true,\"giftMessage\":\"Parabens!\"}"
```

---

## Bloco 4: Explicação dos Padrões Aplicados + UML (17:00 – 25:00 | 8 min)

Exiba o **Diagrama UML de Classes** (`docs/DOCUMENTACAO_TECNICA.md`) e percorra cada padrão abrindo o arquivo real no código:

1. **Builder (Criacional) — ~2,5 min** → Abra `Order.java`:
   - Mostre o construtor `private Order(Builder)` e o método `build()` com as validações cruzadas.
   - Responda brevemente: *sem ele teríamos construtores telescópicos ilegíveis ou setters que permitem pedidos incompletos/inconsistentes*.
2. **Strategy (Comportamental) — ~2,5 min** → Abra `ShippingStrategy.java`, `PacShippingStrategy.java` e `DiscountStrategy.java`:
   - Mostre como `Order` e `OrderService` dependem apenas das interfaces.
   - Destaque: *sem ele teríamos `switch/if-else` crescente violando OCP, ou explosão de subclasses por herança*.
3. **Adapter (Estrutural) — ~3 min** → Abra lado a lado `StripeSdkClient.java` (centavos `long`), `MercadoPagoSdkClient.java` (`double` + `"APROVADO"`), `PayPalSdkClient.java` (`String` + `201`) e `StripePaymentAdapter.java`:
   - Mostre que `OrderService.java` **não importa nenhuma classe de `infrastructure.payment.external`**.
   - Destaque: *adicionar um 4º gateway não altera uma linha do caso de uso de checkout*.

---

## Bloco 5: Análise Crítica (25:00 – 30:00 | 5 min)

Este bloco vale **15% da nota** e costuma ser o diferencial entre uma boa nota e nota máxima. Seja direto e honesto:

1. **Onde decidimos NÃO usar padrões:**
   - **Sem Singleton** no repositório/serviço → preferimos injeção por construtor (`Main`) para preservar testabilidade e evitar estado global.
   - **Sem Factory/Builder** em `Customer`, `Address`, `OrderItem` → `record` do Java 21 já resolve com menos código e validação no construtor compacto.
   - **Sem Observer** para o histórico de eventos → só existe 1 consumidor hoje (timeline interna); aplicar Observer agora seria over-engineering (YAGNI).
   - **Sem Decorator** para embrulho de presente → não é composição recursiva de camadas, é um atributo opcional simples.
2. **Complexidade introduzida e trade-offs:**
   - Mais classes e camadas de indireção (40+ arquivos vs. um script monolítico).
   - Duplicação de campos entre `Order` e `Order.Builder`.
   - Justificativa final: *o custo estrutural se paga pela clareza das fronteiras, facilidade de evolução (OCP) e cobertura de testes isolados.*

---

## Perguntas Frequentes da Banca (e como responder)

- **"Por que não usaram Factory Method para criar as Strategies ou os Adapters?"**
  > *Resposta:* "Os mapas injetados no `OrderService` já desacoplam a seleção em runtime sem precisar de uma hierarquia de criadores. Se no futuro a instanciação de uma estratégia passasse a exigir lógica complexa (ex.: consultar regras no banco de dados ou feature flags), aí sim uma Factory dedicada se justificaria."
- **"Qual a diferença real entre Strategy e Adapter no seu código? Ambos usam interfaces!"**
  > *Resposta:* "A intenção é totalmente diferente: no **Strategy**, nós projetamos tanto a interface quanto todas as implementações para variar algoritmos do *nosso* domínio (frete e desconto). No **Adapter**, a interface dos SDKs externos (`StripeSdkClient`, `MercadoPagoSdkClient`, `PayPalSdkClient`) já existe e é incompatível — o Adapter serve para *traduzir* esses contratos externos para a linguagem do nosso domínio."
- **"Se eu precisar adicionar o PagSeguro amanhã, o que muda?"**
  > *Resposta:* "Criamos apenas `PagSeguroPaymentAdapter implements PaymentGateway`, adicionamos o valor no enum `PaymentMethod` e registramos a instância no `Map` em `Main.java`. Nenhuma classe de domínio (`Order`) ou aplicação (`OrderService`) precisa ser modificada."
