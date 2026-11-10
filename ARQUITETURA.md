# Arquitetura do projeto Kabum

Documento elaborado em 10/11/2026 a partir da análise estática dos dois repositórios locais e das verificações descritas ao final. Representa o estado dos arquivos de trabalho nessa data, incluindo alterações locais preexistentes no frontend, e não necessariamente a versão publicada.

## 1. Visão geral e objetivo

Kabum é um projeto full stack de e-commerce desenvolvido para portfólio. A implementação examinada oferece uma vitrine de produtos com banners, busca textual, navegação por seções e subseções, filtros, detalhes, imagens e ranking por visitas.

O backend disponibiliza consultas de catálogo e uma operação de atualização de visitas. Não foram encontradas implementações completas de autenticação, carrinho, pedidos, checkout ou pagamento.

### Critério de evidência

- **Confirmado no código:** estrutura, configuração ou instrução encontrada nos arquivos examinados. Não significa que o comportamento foi validado em execução.
- **Inferência:** intenção ou relação deduzida da estrutura; requer validação adicional.
- **Não testado:** comportamento que depende da aplicação em execução, da implantação ou de dados reais.
- **Informado pelo responsável:** contexto fornecido sobre o projeto, como a hospedagem do PostgreSQL no Neon.

**O banco real não foi inspecionado.** Não foram feitas consultas ao Neon, migrações ou alterações de dados. A configuração efetiva de produção e a correspondência entre código local e implantação não foram verificadas.

## 2. Arquitetura full stack

```mermaid
flowchart TD
    U[Usuário no navegador] --> A[Angular: AppModule e Router]
    A --> C[Componentes de catálogo e navegação]
    C --> S[KabumServiceService]
    S --> L[Subjects RxJS e localStorage]
    S --> H[HttpClient]
    H --> API[API REST Spring Boot]
    API --> PC[ProductController]
    PC --> PS[ProductService]
    PS --> R[Repositories Spring Data JPA]
    R --> J[Entidades JPA / Hibernate]
    J --> DB[(PostgreSQL)]
```

| Camada | Responsabilidade | Evidência e limite |
|---|---|---|
| Angular | Renderizar páginas, consultar catálogo, filtrar dados em memória e controlar navegação | Confirmado em `src/app` do frontend |
| Spring Boot | Expor REST e delegar leitura/escrita ao acesso a dados | Confirmado em `Controller`, `Service` e `Repository` |
| JPA/Hibernate | Mapear entidades e executar operações de persistência | Confirmado nas dependências, entidades e configuração |
| PostgreSQL | Armazenar os dados utilizados pelo backend | Driver e dialeto confirmados; esquema real não inspecionado |
| Neon | Hospedagem do PostgreSQL | Informado pelo responsável; configuração da conta não inspecionada |
| Render | Destino da URL de API utilizada pelo Angular | Host confirmado no serviço Angular; implantação não inspecionada |

O Angular utiliza a URL fixa `https://apikabum.onrender.com/api/`. Iniciar um backend local não muda automaticamente esse destino. Não há acesso direto ao PostgreSQL pelo frontend no código examinado.

O bootstrap ativo é `platformBrowserDynamic().bootstrapModule(AppModule)`, em `src/main.ts`. Existem arquivos de SSR, como `server.ts`, `src/main.server.ts` e configurações de aplicação standalone, mas não estão conectados ao build ativo em `angular.json`. A presença desses arquivos não comprova SSR funcional.

## 3. Repositórios Git independentes

| Projeto | Raiz local confirmada pelo Git | Branch inspecionada |
|---|---|---|
| Frontend `site_venda` | `C:\Users\Deyvid\Desktop\angular\site_venda` | `master` |
| Backend `Kabum` | `D:\Download\Kabum` | `codex-correcoes` |

O backend está diretamente na segunda pasta. Não foi encontrada a subpasta `D:\Download\Kabum\API\Kabum`; a referência conceitual `API/Kabum` não deve ser confundida com esse caminho local.

Na análise inicial, o backend não apresentava alterações locais reportadas pelo Git. O frontend já continha alterações em componentes, serviço, rotas e estilos, exclusões em `docs` e arquivos LFSR não rastreados. Esses estados não foram corrigidos ou revertidos.

### Organização do frontend

```text
site_venda/
├── angular.json
├── package.json / package-lock.json
├── src/
│   ├── main.ts
│   ├── index.html
│   ├── assets/                 # Imagens e scripts auxiliares de Swiper
│   └── app/
│       ├── app.module.ts
│       ├── app-routing.module.ts
│       ├── components/
│       └── services/
└── docs/                       # Destino configurado do build
```

### Organização do backend

```text
Kabum/
├── build.gradle
├── gradle/wrapper/
├── Dockerfile
├── src/main/java/com/Kabum/Kabum/
│   ├── KabumApplication.java
│   ├── Controller/
│   ├── Service/
│   ├── Repository/
│   └── Entity/
└── src/
    ├── main/resources/application.properties
    └── test/java/com/Kabum/Kabum/KabumApplicationTests.java
```

Os caminhos de frontend citados nas próximas seções são relativos à raiz `site_venda`. Os links relativos de backend apontam para este repositório.

## 4. Frontend Angular

| Componente ou serviço | Responsabilidade confirmada |
|---|---|
| `AppComponent` | Compõe navbar, `router-outlet` e footer |
| `HomeComponent` | Compõe banner e navegação; acompanha a cor emitida pelo serviço |
| `NavigationComponent` | Compõe `ApiKabumComponent` e `BannerPairComponent` |
| `NavbarComponent` | Carrega produtos para busca local; consulta seções/subseções e controla menus |
| `BannerComponent` | Controla banners estáticos, temporização, pausa e cor de fundo |
| `ApiKabumComponent` | Exibe produtos e temporizadores; navega ao detalhe e tenta atualizar visitas |
| `BannerPairComponent` | Exibe marcas, destaques, seções e ranking por visitas; filtra por departamento |
| `ProductFilterComponent` | Combina produtos, seções, subseções, categorias e vínculos; aplica filtros locais |
| `ProductMainComponent` | Seleciona produto pelo nome; monta galeria, zoom e relacionados |
| `FooterComponent` | Consulta seções e reage ao estado do menu |
| `KabumServiceService` | Centraliza chamadas HTTP, Subjects RxJS, estado em `localStorage`, navegação e temporizadores |

Os componentes ficam em `src/app/components`; o serviço principal fica em `src/app/services/kabum-service.service.ts`.

`ProductsSaleComponent`, `ProductPageComponent` e `ProductPrincipalComponent` são estruturas vazias ou sem participação nas rotas principais examinadas. `resolve-router.resolver.ts` está vazio.

`LfsrService`, em `src/app/services/lfsr-py.service.ts`, declara `POST http://localhost:8000/config-lfsr`, com corpo `{ grau: number[], seed: number[] }`. Não foi encontrado consumidor desse serviço na aplicação nem endpoint correspondente no Spring Boot. A eventual API Python não foi inspecionada e não está representada como funcionalidade integrada.

### Rotas ativas

Definidas em `src/app/app-routing.module.ts`:

| Rota | Destino |
|---|---|
| `/` | Redireciona para `/home` |
| `/home` | `HomeComponent` |
| `/Product` e `/Product/:productName` | `ProductMainComponent` |
| `/Filter` | `ProductFilterComponent` |
| `/Filter/:filterName` | `ProductFilterComponent` |
| `/Filter/:filterName/:subsectionName` | `ProductFilterComponent` |
| `/Filter/:filterName/:subsectionName/:parentName` | `ProductFilterComponent` |

Produtos e taxonomias são identificados na navegação por nomes. A unicidade desses nomes não foi comprovada. O serviço mantém nomes selecionados em `localStorage`, enquanto as páginas também leem parâmetros de rota.

## 5. Backend Java

O ponto de entrada é [KabumApplication.java](src/main/java/com/Kabum/Kabum/KabumApplication.java), anotado com `@SpringBootApplication`.

### Controller e service

- [ProductController](src/main/java/com/Kabum/Kabum/Controller/ProductController.java): único controller encontrado; expõe oito GETs e um PUT. Possui `@CrossOrigin(origins = "*")` e retorna entidades diretamente.
- [ProductService](src/main/java/com/Kabum/Kabum/Service/ProductService.java): único service encontrado; delega as leituras a `findAll()` e executa atualização de visitas sob `@Transactional`.

Não foram encontradas camadas de DTO, autenticação, autorização ou tratamento global de exceções no código Java examinado.

### Repositories e entidades

| Repository | Entidade |
|---|---|
| `ProductRepo` | `Product` |
| `ImagesRepo` | `Images` |
| `BrandsRepo` | `Brands` |
| `DepartmentsRepo` | `Departments` |
| `SectionRepo` | `Section` |
| `SubsectionRepo` | `Subsection` |
| `CategoriesRepo` | `Categories` |
| `ProductCategoryRepo` | `ProductCategory` |

Todos estendem `JpaRepository<Entidade, Integer>`. As entidades utilizam Jakarta Persistence e Lombok, incluindo `@Data`, e várias também possuem getters manuais.

[ProductRepo](src/main/java/com/Kabum/Kabum/Repository/ProductRepo.java) declara a única escrita específica encontrada:

```java
@Modifying
@Query("UPDATE Product p SET p.visits = :visits WHERE p.id_Product = :id")
void updateVisits(@Param("id") int id, @Param("visits") int visits);
```

A consulta é parametrizada. Ela substitui o total recebido; não incrementa o contador de forma atômica e não retorna a quantidade de linhas afetadas.

## 6. Endpoints REST e consumidores

Todos os endpoints Spring abaixo passam por `ProductController → ProductService`.

| Método | Caminho Spring | Repository | Consumidores Angular |
|---|---|---|---|
| GET | `/api/products` | `ProductRepo` | Navbar, ApiKabum, BannerPair, ProductFilter, ProductMain |
| GET | `/api/images` | `ImagesRepo` | ProductMain |
| GET | `/api/brands` | `BrandsRepo` | BannerPair |
| GET | `/api/departments` | `DepartmentsRepo` | BannerPair, ProductMain |
| GET | `/api/section` | `SectionRepo` | Navbar, BannerPair, ProductFilter, Footer |
| GET | `/api/subsection` | `SubsectionRepo` | Navbar, BannerPair, ProductFilter |
| GET | `/api/categories` | `CategoriesRepo` | ProductFilter |
| GET | `/api/productCategory` | `ProductCategoryRepo` | ProductFilter |
| PUT | `/api/products/{id}/visits` | `ProductRepo` | ApiKabum, BannerPair e rotina de atualização em ProductFilter |

Os GETs retornam listas de entidades, sem envelope ou paginação. Não existem endpoints específicos de busca, filtro, produto por ID ou imagens por produto no controller examinado.

**Incompatibilidade confirmada:** `updateProductVisits()` no Angular monta `/api/{id}/visits`, sem o segmento `products`. Esse caminho não corresponde ao PUT do controller.

O corpo declarado é `{ "visits": inteiro }`. O Spring recebe `Map<String, Integer>` e o método retorna `void`, sem corpo de resposta. Não há validação explícita de valores negativos, existência do produto ou nulidade. Corpo sem a chave gera `IllegalArgumentException`; a resposta HTTP efetiva dos casos de erro não foi testada.

### Campos JSON consumidos

| Recurso | Exemplos de campos utilizados pelo frontend |
|---|---|
| Produto | `idProduct`, `name_Product`, `price`, `stock_Quantity`, `discount`, `imageUrl`, `visits`, `maker`, `scId`, `sbcId` |
| Imagem | `productId`, `imageUrl` |
| Marca | `imageUrl1` |
| Departamento | `productId`, `dtName`, `dtCategory2` |
| Seção | `id`, `name`, `url` |
| Subseção/categoria | `id`, `name`, `scId`, `parentId`; categorias também usam `sbcId` |
| Produto–categoria | `idProduct`, `ctId` |

Os getters indicam suporte aos nomes principais consumidos. Entretanto, getters manuais coexistindo com Lombok podem produzir propriedades equivalentes sob nomes diferentes. O JSON exato não foi capturado em execução nem validado por teste de serialização. `Brands.getImageUr2()` também apresenta provável erro de nome; o template examinado usa a primeira imagem.

O uso amplo de `any` no Angular não valida esses contratos, tipos ou nulidade em compilação.

## 7. Fluxos principais

### Home e consulta de catálogo

Navbar, cards, BannerPair e footer fazem consultas próprias. O mesmo catálogo e as mesmas seções podem ser baixados mais de uma vez. Não foi encontrado cache HTTP compartilhado no serviço.

Banners são controlados no frontend. Descontos exibidos são calculados nos templates a partir de `price` e `discount`. O ranking é calculado no navegador a partir de `visits`.

### Busca e detalhe de produto

```mermaid
sequenceDiagram
    participant U as Usuário
    participant N as Navbar
    participant A as API Spring
    participant P as ProductMain
    N->>A: GET /api/products
    A-->>N: Lista de produtos
    U->>N: Digita busca
    N->>N: Filtra nomes com includes()
    U->>N: Seleciona resultado
    N->>P: Navega por productName
    P->>A: GET /api/products
    A-->>P: Lista de produtos
    P->>P: Localiza primeiro nome correspondente
    P->>A: GET /api/images
    A-->>P: Lista de imagens
    P->>P: Filtra imagens por productId
    P->>A: GET /api/departments
    A-->>P: Lista de departamentos
    P->>P: Calcula produtos relacionados
```

O diagrama representa as chamadas e a intenção de processamento do código; não certifica execução bem-sucedida. Relacionados são calculados por departamento, categoria e fabricante. Não existe mecanismo de recomendação separado.

### Filtros

`ProductFilterComponent` lê o nome mais específico da rota, carrega produtos e vínculos produto–categoria e consulta seção → subseção → categorias. Depois associa IDs em memória e aplica faixa de preço e seleção de categorias.

A sincronização atual é incompleta: métodos que retornam `void` após `subscribe()` são usados com `await`. Portanto, os produtos e vínculos podem não ter chegado quando os filtros são montados. Esse risco decorre do código; não foi reproduzido com rede controlada.

### Visitas

1. Cards de ApiKabum e BannerPair calculam `produto.visits + 1`.
2. O serviço tenta enviar PUT ao caminho incompatível descrito acima.
3. O componente continua a navegação ao detalhe, independentemente da conclusão da escrita.
4. No backend, a operação disponível substitui o total pelo valor recebido.

Acesso pela busca e seleção de relacionados não passam pelo mesmo registro. O contador não representa necessariamente toda abertura de produto. Mesmo após corrigir o caminho, concorrência e manipulação do total pelo cliente continuariam possíveis.

## 8. Estrutura de dados inferida das entidades JPA

Os nomes abaixo são os declarados nas anotações. **Não constituem um inventário do esquema real do Neon.**

| Entidade | Tabela | Identificador mapeado | Demais colunas mapeadas |
|---|---|---|---|
| Product | `product` | `id_product` | `name_product`, `price`, `stock_quantity`, `discount`, `maker`, `delivery`, `imageUrl`, `visits_product`, `sc_id`, `sbc_id` |
| Images | `images` | `image_id` | `product_id`, `image_url` |
| Brands | `brands` | `br_Id` | `br_Name`, `br_ImageUrl1`, `br_ImageUrl2` |
| Departments | `departments` | `dt_id` | `id_product`, `dt_name`, `dt_category1`, `dt_category2`, `dt_category3` |
| Section | `section` | `sc_Id` | `sc_Name`, `sc_Url` |
| Subsection | `subsection` | `sbc_Id` | `sbc_Name`, `sc_Id`, `parent_Id` |
| Categories | `categories` | `ct_Id` | `ct_Name`, `sc_Id`, `sbc_Id`, `parent_Id` |
| ProductCategory | `product_category` | `pc_id` | `id_product`, `ct_id` |

Preço e desconto são `Double`; estoque é `Integer`; identificadores e visitas são `int`; nomes e URLs são `String`. Não foram encontradas anotações `@GeneratedValue` nos IDs.

### Vínculos lógicos inferidos

```mermaid
flowchart LR
    P[product] -. sc_id .-> S[section]
    P -. sbc_id .-> SS[subsection]
    I[images] -. product_id .-> P
    D[departments] -. id_product .-> P
    SS -. sc_Id .-> S
    SS -. parent_Id .-> SS
    C[categories] -. sc_Id .-> S
    C -. sbc_Id .-> SS
    C -. parent_Id .-> C
    PC[product_category] -. id_product .-> P
    PC -. ct_id .-> C
```

As setas representam relações sugeridas pelos campos e pelo uso no frontend, **não foreign keys verificadas**. Não há associações JPA `@ManyToOne`/`@OneToMany`; os vínculos são campos escalares. Não foi identificado vínculo JPA entre `brands` e `product`; o produto possui `maker` textual.

### Configuração de persistência

Confirmado em [application.properties](src/main/resources/application.properties):

- URL, usuário e senha são lidos de placeholders de ambiente, sem fallback literal nesses campos. Valores e credenciais não são reproduzidos aqui.
- Driver `org.postgresql.Driver` e dialeto PostgreSQL.
- `spring.jpa.hibernate.ddl-auto=update`.
- `spring.jpa.show-sql=true`.
- Estratégia física `PhysicalNamingStrategyStandardImpl`.

Não foram encontradas migrações SQL/Flyway/Liquibase no código examinado. Com `ddl-auto=update`, iniciar o contexto pode alterar o esquema da conexão configurada. Isso motivou não iniciar o Spring nem executar `contextLoads()` durante a análise.

Permanecem desconhecidos: tipos SQL reais, precisão monetária, constraints, índices, sequências, nulidade, integridade referencial, dados órfãos, permissões do usuário, configuração efetiva de TLS e correspondência entre esquema e entidades.

## 9. Dependências e versões identificadas

| Tecnologia | Versão identificada | Fonte |
|---|---|---|
| Angular core e CLI | `17.3.3` | `package-lock.json` |
| TypeScript | `5.4.4` | `package-lock.json` |
| Swiper | `11.1.4` | `package-lock.json` |
| Lodash | `4.17.21` | `package-lock.json` |
| RxJS | Faixa `~7.8.0` | `package.json` |
| Zone.js | Faixa `~0.14.3` | `package.json` |
| Angular Material/CDK | Faixa `^17.3.10` | `package.json` |
| ngx-slider | Faixa `^17.0.2` | `package.json` |
| Java | Compatibilidade de fonte `17` | `build.gradle` |
| Spring Boot | `3.2.5` | `build.gradle` |
| Spring dependency-management plugin | `1.1.4` | `build.gradle` |
| Gradle Wrapper | `8.7` | `gradle/wrapper/gradle-wrapper.properties` |
| PostgreSQL JDBC | Declarada `42.6.0` | `build.gradle` |
| Imagem Java do container | `eclipse-temurin:17-jre` | `Dockerfile` |

O backend usa starters Web, Data JPA e Test, além de Lombok. A versão resolvida de cada dependência transitiva não foi inventariada. Há também dependência runtime do conector MySQL, embora a configuração examinada seja PostgreSQL.

O frontend declara bibliotecas adicionais como jQuery, Slick, `ng-magnizoom`, `ng-magnify` e `ngx-image-zoom`. Declaração em `package.json` não comprova uso ativo de cada biblioteca. Os testes usam Jasmine/Karma.

O Dockerfile copia `build/libs/*.jar`, expõe a porta 8080 e executa `java -jar app.jar`; pressupõe artefato Java previamente construído. A construção e a execução do container não foram validadas.

### Situação de suporte e segurança

Na consulta documental realizada durante o diagnóstico:

- Angular 17 consta entre as versões fora de suporte na [matriz oficial do Angular](https://angular.dev/reference/versions).
- Spring Boot 3.2 encerrou suporte open source com 3.2.12, segundo o [anúncio oficial](https://spring.io/blog/2024/11/21/spring-boot-3-2-12-available-now/).
- pgJDBC 42.6.0 antecede a correção da CVE-2024-1597. A [nota oficial de 42.6.1](https://jdbc.postgresql.org/changelogs/2024-02-21-42.6.1-release/) descreve condições específicas envolvendo `SimpleQuery` e formato da consulta. Essas condições de exploração não foram confirmadas no projeto.

Essas observações não equivalem a uma auditoria completa de vulnerabilidades ou a uma comprovação de exploração.

## 10. Problemas conhecidos e limitações

Prioridades: **P1** para integridade e fluxos principais; **P2** para confiabilidade e funcionalidades incompletas; **P3** para organização e manutenção. Os problemas foram documentados, não corrigidos.

| Prioridade | Achado | Evidência principal | Grau de confirmação |
|---|---|---|---|
| P1 | PUT de visitas omite `products` no Angular | `src/app/services/kabum-service.service.ts:154`; `ProductController.java:77` | Divergência confirmada no código |
| P1 | Visitas substituídas pelo total do cliente, sem validação explícita, autenticação ou controle de concorrência | `ProductController.java:30,77`; `ProductRepo.java:13` | Implementação confirmada; impacto em produção não testado |
| P1 | Inicialização pode modificar esquema com `ddl-auto=update` | `application.properties:9` | Configuração confirmada; nenhuma inicialização realizada |
| P1 | Filtros usam `await` em métodos que retornam `void` após `subscribe()` | `product-filter.component.ts:129,157,170` | Defeito de sincronização identificado; reprodução pendente |
| P1 | Filtros presumem que posição no array é `ctId - 1` | `product-filter.component.ts:707,818` | Premissa confirmada; dados reais não examinados |
| P1 | Detalhe acessa produto e primeira imagem sem guarda nesses pontos | `product-main.component.ts:259,272` | Caminhos de falha identificados; execução pendente |
| P1 | Testes TypeScript não compilam | `resolve-router.resolver.spec.ts:3`; `lfsr-py.service.spec.ts:3` | Confirmado por `tsc --noEmit` |
| P2 | Ranking por departamento coloca objetos em `mostSearch` e depois altera suas visitas para `-1`; clique calcula zero | `banner-pair.component.ts:359,364,495` | Fluxo de mutação confirmado; escrita atualmente também depende do PUT incorreto |
| P2 | Agrupamento substitui filhos acumulados se o pai vier depois | `product-filter.component.ts:418` | Dependência de ordenação confirmada no algoritmo |
| P2 | Cards de resultados, ordenação, quantidade exibida e compra sem ações completas correspondentes | `product-filter.component.html:412,450,554`; `product-main.component.html:217` | Ausência de ligação funcional nos trechos examinados |
| P2 | Formulário oculto altera visitas de IDs fixos | `product-filter.component.html:531` | Confirmado; ocultação por CSS não é autorização |
| P2 | Intervalos e subscriptions podem sobreviver à navegação; banner não limpa todos os timeouts ao destruir | Serviço principal:184; `banner.component.ts:51`; `product-main.component.ts:41` | Gestão incompleta identificada; medição em navegador pendente |
| P2 | Busca, detalhe e filtros baixam coleções completas e repetidas | `ProductService.java`; componentes consumidores | Confirmado; desempenho sob volume não medido |
| P2 | Frete grátis baseado na paridade do ID e prazo de ofertas calculado a partir da abertura | `banner-pair.component.html:204`; temporizadores do serviço | Lógica demonstrativa confirmada |
| P2 | Dinheiro representado por `Double` e desconto calculado no cliente | `Product.java:29`; templates | Modelo confirmado; erros de arredondamento não quantificados |
| P2 | JSON sem DTO e frontend com `any` | Entidades e serviço Angular | Acoplamento confirmado; serialização real não testada |
| P2 | Swiper via npm e CDN 11 coexistem com CSS 9 em componentes | `src/index.html`; templates ApiKabum e ProductMain | Mistura confirmada; compatibilidade visual não testada |
| P3 | `savedParentName` é inicializado com a chave `subsectionName` | Serviço principal:60 | Confirmado no código |
| P3 | Arquivos SSR e componentes residuais não integram o fluxo ativo; conector MySQL permanece declarado | Configurações Angular e `build.gradle` | Confirmado no escopo examinado |

### Funcionalidades não implementadas de ponta a ponta

- Cadastro, login, sessão e autorização de usuários.
- Carrinho persistente, pedidos, checkout e pagamento.
- Reserva/baixa de estoque e validação comercial de compra no backend.
- Cálculo real de frete associado a endereço.
- Administração do catálogo por endpoints de criação, alteração e exclusão.
- Busca, paginação e filtros executados no servidor.
- Política uniforme e confiável para contabilizar visitas.

Elementos visuais com textos como “COMPRAR”, estoque, avaliação ou frete não comprovam implementação dessas regras.

## 11. Validações e limites da análise

### Verificações realizadas no diagnóstico

| Verificação | Resultado |
|---|---|
| Leitura dos dois projetos e identificação de raiz/branch Git | Realizada |
| Comparação estática entre chamadas Angular e mappings Spring | Realizada |
| `tsc -p tsconfig.app.json --noEmit --incremental false` | Sem diagnósticos |
| `tsc -p tsconfig.spec.json --noEmit --incremental false` | TS2306 no resolver vazio e TS2724 no import LFSR |
| Build Angular e validação de templates | Não executados |
| Navegador, Karma e testes ponta a ponta | Não executados |
| Gradle, Spring e `contextLoads()` | Não executados |
| API publicada, Render e Neon | Não acessados |

O teste Java existente é um `@SpringBootTest` com `contextLoads()`. Os testes Angular são predominantemente testes de criação; há expectativas residuais do template inicial e configuração insuficiente de dependências em vários specs. A passagem do compilador da aplicação não valida templates, DOM, HTTP ou persistência.

### Validações necessárias em etapa posterior

1. Contratos dos oito GETs e do PUT com testes HTTP Angular e MockMvc, incluindo serialização, tipos, campos ausentes e erros.
2. Persistência em PostgreSQL isolado e descartável, sem credenciais do Neon, para validar mapeamentos e transações.
3. Visitas sob concorrência e entradas inválidas; existência de produto e política contra manipulação.
4. Filtros com latências diferentes, listas embaralhadas, IDs não consecutivos, filhos antes dos pais e combinações de categorias.
5. Detalhes com produto inexistente, sem imagens, nomes duplicados, caracteres especiais e troca rápida de rota.
6. Fluxos home → busca → detalhe e seção → filtros → detalhe, incluindo mobile e falha de API.
7. Descarte de timers, observers e subscriptions após navegação repetida.
8. Build, testes e comportamento de recarga de URLs no hosting.
9. Em etapa explicitamente definida, inspeção somente leitura do esquema real para confrontar tabelas, constraints e índices com os mapeamentos.

Este documento descreve a arquitetura observada e as limitações conhecidas. Não certifica o funcionamento integrado nem a integridade do banco implantado.
