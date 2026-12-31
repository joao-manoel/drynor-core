---
name: drynor-native-interfaces
description: Cria e corrige interfaces nativas de jogo do Drynor revision 727 a partir de referências visuais, com molduras, abas, listas, botões, CS2 e integração Kotlin. Use para menus e gerenciadores dentro do cliente; não para sites ou páginas da wiki.
---

# Interfaces nativas do Drynor

Produzir interfaces no estilo nativo mostrado pelo usuário: pedra e metal escuros, painéis marrons, títulos e ações em laranja/dourado, tipografia do cache e controles com aparência de RuneScape. A referência visual fornecida para a tarefa orienta o layout; o Titles Manager é um exemplo, não um molde obrigatório para toda interface.

## Contexto e escopo

- Trabalhar nos repositórios originais em `A:/dev/drynor`, preservando edições locais. Ler o AGENTS do repositório dono e `drynor-core/.agents/skills/drynor-code-standards/SKILL.md`.
- Para fontes, hooks e compilação CS2, carregar `drynor-cs2-engineer`; para eventos de gameplay, `drynor-kotlin-plugins`, nas mesmas skills compartilhadas. Esta skill acrescenta o contrato visual e as verificações de entrega.
- Uma referência de tela não autoriza copiar seus títulos, preços, requisitos ou desbloqueios. Preservar as regras atuais, salvo mudança de gameplay solicitada pelo usuário. Textos em jogo são em inglês.
- Não alterar cliente/RuneLite, CSS da wiki ou infraestrutura para contornar um problema de composição da interface. Deploy depende do escopo autorizado na conversa; esta skill não concede essa autorização.

## Construção visual

1. Ler a referência como geometria: dimensões, margens, cabeçalho, botão de fechar, abas, painéis, linhas, barras de rolagem e rodapé. Manter botões de ação no rodapé, sem sobreposição com texto ou moldura. Adaptar as dimensões ao conteúdo; 486 × 306 é o exemplo do Titles Manager.
2. Antes de escolher sprites, extrair e visualizar os frames reais do cache ativo com suas dimensões e transparência. IDs consecutivos não garantem uma ordem de peças. Usar o mapa verificado em [references/native-patterns.md](references/native-patterns.md) como ponto de partida, reconfirmando os assets se o cache mudar.
3. Compor cantos em tamanho natural e repetir somente bordas/fundos apropriados. Considerar a margem transparente do sprite e o recorte pelo pai. Uma moldura interna deslocada pode cobrir o título mesmo quando o texto está nas coordenadas esperadas.
4. Desenhar fundos antes do texto. Garantir que bordas, destaques e irmãos posteriores não cubram letras nem interceptem cliques. Abas e botões devem ter uma moldura contínua; nenhum canto triangular deve se repetir pelo centro do botão.
5. Listas usam área delimitada, linhas regulares, fundos discretamente alternados, separadores e seleção legível. Dimensionar os fundos para a capacidade real da lista; não copiar o limite de 48 fundos de um exemplo para listas maiores. Prever nomes longos e lista vazia.
6. Centralizar rótulos de botões e cabeçalhos; alinhar descrições e requisitos ao topo da área de rolagem. Medir a fonte nativa, ajustar a extensão do texto e evitar que o conteúdo comece no meio do painel. Não fixar uma altura grande e centralizar o texto nela.
7. Usar barras de rolagem nativas quando necessárias. Recalcular a extensão ao mudar de categoria; preservar a posição apenas quando fizer sentido. Conferir o comportamento tanto em modo fixo quanto redimensionável.

## Contrato com o servidor

- Definir interface, componentes, pais, áreas clicáveis e argumentos de scripts antes de conectar o handler. Preservar IDs em correções visuais quando o contrato continua válido.
- Verificar IDs livres no cache ativo e na fonte; atualizar os índices, gamevals e suas contagens conforme o esquema real. Usar as constantes geradas no Kotlin.
- Manter componentes estáticos e filhos dinâmicos compatíveis com o leitor do cliente. Conferir filhos contíguos, event masks, opções e hooks; uma aparência correta não prova que o clique será recebido.
- Separar seleção/prévia de confirmação. Validar interface aberta, operação, índice, estado do jogador e elegibilidade no servidor ao aplicar a ação. Nunca confiar apenas no status mostrado no cliente.
- Reutilizar os fluxos autoritativos de compra, desbloqueio, persistência e aparência. Limpar estado transitório ao fechar. Prévia de títulos deve respeitar prefixos/sufixos e escapar caracteres de marcação do nome.
- Confirmar que o hook de startup é encontrado pelo scanner atual. No scanner verificado do Drynor, a descoberta procura `com.rs`; um bridge fino nesse namespace pode delegar para a implementação `org.drynor`. Verificar a implementação atual antes de assumir essa restrição.

## Cache e instalação controlada

- Registrar revisão Git e edições locais de `cache-unpacked`. Usar histórico/diffs dos assets afetados para mudanças e rollback, sem novos backups completos de cache. As regras atualizadas pelo usuário em 02/12/2026 prevalecem sobre orientações históricas de backup.
- Confirmar correspondência entre a fonte usada e os bytes do runtime antes de substituir assets. Não reempacotar fonte antiga sobre o cache canônico `A:/dev/drynor/cache`.
- Compilar os assets afetados em `drynor-core/build/<tarefa>` e validar encode/decode antes da instalação. Para uma alteração pequena, preferir atualização dos archives afetados; comparar todos os containers não relacionados e reler os arquivos gravados.
- Parar consumidores do cache antes da escrita. Se houver jogador conectado, concluir logout e persistência antes de parar o world. Na implementação verificada, a remoção do jogador ocorre após o callback de save; não tratar a aceitação de um pedido de logout como confirmação de que o save terminou.
- Reiniciar somente serviços autorizados, com reconstrução automática de cache desativada e um Gradle por vez. Não mudar permissões nem usar outro caminho para contornar uma rejeição de ferramenta; informar o bloqueio concreto.
- Evidências e documentação operacional ficam em `DOCS/<projeto>/`; binários temporários ficam em `build`, fora de DOCS.

## Validação e entrega

Antes de instalar, inspecionar uma prévia com sprites e glifos reais. Comparar com a referência: cabeçalho inteiro, cantos sem repetição, fechamento dentro da moldura, rodapé legível, separadores, destaque e texto sem corte. Uma composição diagnóstica pode não executar hooks nem barras dinâmicas; identificá-la como tal.

Depois da instalação, verificar os bytes lidos de volta e a decodificação pelo leitor real 727. Quando houver mudança de gameplay ou registro, testar elegibilidade, cliques inválidos, confirmação e descoberta do handler; executar os checks exigidos pelo repositório, sem builds concorrentes.

A validação visual em jogo deve observar a interface realmente aberta, abas, rolagem, nomes/textos longos, estados bloqueado/liberado, confirmar/remover e fechar/reabrir. Não chamar o layout de aprovado apenas porque compilou ou decodificou. Se a captura ou o login impedir a conferência, entregar a implementação revisável e explicitar essa pendência, sem inventar sucesso.

Informar o que mudou, acesso no jogo, testes executados, situação do cache/serviços e limitações. Não prometer correspondência pixel a pixel sem evidência visual correspondente.
