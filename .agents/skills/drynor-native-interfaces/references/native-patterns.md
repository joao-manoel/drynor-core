# Referências nativas verificadas

Dados derivados do Titles Manager em 04/12/2026. Servem para o cache Drynor examinado, não como IDs universais de outra revisão.

## Botões de nove peças

| Papel | Sprite | Tratamento |
|---|---:|---|
| Canto superior esquerdo | 913 | Natural, sem repetição |
| Canto superior direito | 914 | Natural, sem repetição |
| Canto inferior esquerdo | 915 | Natural, sem repetição |
| Canto inferior direito | 916 | Natural, sem repetição |
| Borda esquerda | 917 | Repetir verticalmente |
| Borda superior | 918 | Repetir horizontalmente |
| Borda direita | 919 | Repetir verticalmente |
| Borda inferior | 920 | Repetir horizontalmente |

As oito peças têm canvas 9 × 9 no cache auditado. Para botão `(x, y, w, h)`, colocar cantos em `(x,y)`, `(x+w-9,y)`, `(x,y+h-9)` e `(x+w-9,y+h-9)`. As bordas preenchem somente o intervalo entre os cantos. Conferir tamanhos mínimos antes de calcular `w-18` e `h-18`.

A falha da primeira versão veio de tratar 914 como borda superior e 916 como borda esquerda. O resultado eram triângulos repetidos por todo o botão. A correção exige o papel real de cada frame, não somente mudar o modo de repetição.

## Outros assets

| Uso | Sprite | Observação |
|---|---:|---|
| Textura marrom | 297 | Canvas 88 × 60; repetição apropriada como fundo |
| Moldura externa | 820–827 | Canvas 32 × 32; observar transparência e offsets |
| Faixa do cabeçalho | 1124 | Canvas 32 × 32; conferir trecho pintado na composição |
| Fechar | 535 | Canvas auditado 26 × 23; respeitar sua área pintada |

A moldura usa 820 topo, 821 esquerda, 822 base, 823 direita, 824 canto superior esquerdo, 825 superior direito, 826 inferior esquerdo e 827 inferior direito. A correção de 3080 compensou a faixa transparente do topo com `y=-13` e a lateral esquerda com `x=-13`. Esses offsets foram medidos nesse skin: não aplicá-los a outro conjunto sem inspecionar os sprites.

Fontes 494–496 foram usadas no exemplo. Inspecionar glifos, métricas, cor e sombra no cache atual. Não substituir por uma fonte do sistema para concluir que o texto cabe no cliente.

## Exemplo Titles Manager

A janela tem 486 × 306 e interface 3080. **3080 e script 6649 já estão ocupados**; não reutilizar esses IDs para outro recurso.

| Região/ação | Componentes |
|---|---|
| Raiz | 0 |
| Fechar / título | 5 / 6 |
| Abas Boss, Loyalty, Misc | 10, 11, 12 |
| Cabeçalho da categoria | 15 |
| Prévia / status | 20 / 21 |
| Área / texto da descrição | 22 / 23 |
| Cabeçalho / área / texto de requisitos | 24 / 25 / 26 |
| Apply / Clear Title | 30 / 31 |
| Contêiner da lista | 40 |
| Holders das barras lista, descrição, requisitos | 41, 42, 43 |
| Linhas clicáveis | 100–179 |
| Contornos de seleção | 200–279 |

O script 6649 recebe dois inteiros: quantidade de linhas e indicador de reinício da rolagem. A lista usa linhas de 21 px e viewport de 187 px. A descrição tem largura 186 e viewport 106; requisitos têm largura 186 e viewport 59. Os valores são do contrato existente, não limites de qualquer interface nova.

`PARAHEIGHT` no cliente examinado chama `FontMetrics.getLineCount` (`MathStringOps.kt`); portanto retorna linhas, não altura em pixels. O exemplo multiplica por 12, sua altura de linha, e acrescenta margem. Conferir essa relação ao mudar a fonte ou o `lineHeight`.

A composição corrigida é [titles-v2-native-assets-preview.png](titles-v2-native-assets-preview.png). Ela usa sprites e glifos do cache, mas não é uma captura do renderizador completo. Barras dinâmicas e ações precisam de conferência no cliente. A captura do usuário reprovou a primeira versão; não há confirmação em jogo da versão corrigida registrada nesta skill.

## Fontes para investigar ou adaptar

No workspace original:

- `A:/dev/drynor/cache-unpacked/interfaces/3080/`: componentes corrigidos.
- `A:/dev/drynor/cache-unpacked/clientscripts/clientscript/drynor_titles_layout.ts`: dimensionamento e barras nativas.
- `A:/dev/drynor/DOCS/world/titles/fix-interface-v2.py`: reparo específico da primeira versão. Não é um gerador genérico nem deve ser executado contra outra interface.
- `A:/dev/drynor/DOCS/world/titles/sprite-audit.png`: inspeção dos sprites.
- `A:/dev/drynor/DOCS/world/titles/cache-readback-v2.json`: leitura de volta dos 428 componentes, 148.569 containers não relacionados preservados e script sem alteração.
- `A:/dev/drynor/drynor-world-server/src/main/kotlin/org/drynor/world/content/titles/`: contrato e validação de ações no servidor.
- `A:/dev/drynor/drynor-world-server/src/main/kotlin/com/rs/game/content/titles/TitlesStartup.kt`: bridge para o scanner de startup existente.

Os exemplos têm caminhos e IDs específicos. Ler as versões atuais antes de reutilizar. Uma correção só de visual não deve alterar os títulos e requisitos existentes.
