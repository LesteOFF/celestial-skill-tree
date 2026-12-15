# Ideias: novos temperos do setor Colono

Fonte: código atual (`SkillEffect.Seasoning`, `CookedFood`, `CookedMeals`, temas `spice_rack`, `well_fed`, `bakers_oven` em `skill_themes/colonist`). Gerado em 2026-12-09.

## Como um tempero funciona hoje
Um tempero é só um bloco JSON dentro de um nó: `id`, `effect` (qualquer efeito registrado), `duration_ticks`, `amplifier` e um `item_tag` opcional (só entra em comidas dessa tag). Por isso, **todo tempero que dá um efeito de poção custa só JSON + tradução + ícone**, sem Java. Temperos que fazem outra coisa (dar XP, mudar a comida, afetar outro jogador) precisam de código novo em `CookedMeals.apply`.

## Limites considerados
- Máximo de 2 temperos por prato (3 com keystone): temperos novos competem pela mesma vaga, então cada um precisa de um motivo para ser escolhido.
- Com Quality Food instalado, a duração não cresce com a qualidade (fica ×1).
- Tempero dependente de mod usa `requires_mod`, como o Nutritivo faz com o Farmer's Delight.
- Todo tempero novo ganha ícone novo do Game_Icons_Net pelo pipeline da casa (`gerar_colono.py`).
- Testes: gametest + QA visual com prints sempre.

## Pequenas
*Só JSON, tradução e ícone. Cada uma entra num tema que já existe ou num novo.*

1. **Refrescante (Respiração Aquática)**: peixe cozido deixa respirar debaixo d'água por 30s. Dá ao Pescador um motivo para cozinhar o que pescou.
   Como: tempero com `item_tag: minecraft:fishes` num nó do tema de pesca.
2. **Leve (Velocidade I)**: pratos leves, como saladas e frutas, dão +20% de velocidade por 45s. Bom para quem viaja.
   Como: tempero com uma tag nova `celestialskilltree:light_meals` (precisa criar a tag).
3. **Adocicado (Pressa I)**: doces, como bolo, torta e biscoito, dão Pressa para minerar e colher mais rápido.
   Como: tempero com tag de doces (criar `celestialskilltree:sweets`). Combina com o Lavrador.
4. **Iluminado (Visão Noturna)**: cenoura dourada e comidas com cenoura dão visão noturna por 60s. Útil em caverna.
   Como: tempero com tag `celestialskilltree:carrot_meals`.
5. **Defumado (Resistência I)**: carnes dão −20% de dano recebido por 20s. O "tanque" da cozinha.
   Como: tempero com `item_tag: c:foods/cooked_meat` (ou equivalente). Duração curta porque é forte.
6. **Pena (Queda Lenta)**: comidas com ovo ou frango deixam cair devagar por 15s. É divertido para construir e explorar.
   Como: tempero com tag de pratos de frango e ovo.
7. **Reconfortante II**: no lugar de criar algo novo, um nó raro sobe o amplificador do Reconfortante para Regeneração II.
   Como: o mesmo `id` com `amplifier: 1` num notável. Precisa decidir a regra para quando os dois existem (fica o maior).

## Médias
*Precisam de um pouco de Java ou de lógica nova.*

8. **Saboroso (XP ao comer)**: em vez de um efeito, a comida dá XP ao ser comida, de 3 a 9 conforme a qualidade. Isso conversa com o sistema de pontos da árvore.
   Como: novo tipo de tempero sem `effect`. `CookedMeals.apply` já tem o gancho, e a ação `grant_experience` já existe em `Triggers`.
9. **Conservado (comida que não estraga)**: com mods de comida que estraga (Spoiled, Diet), o prato temperado dura o dobro. Sem esses mods, o tempero não aparece.
   Como: `requires_any_mod` e uma integração por mod. Precisa olhar a API de cada um.
10. **Partilhado (efeito em quem está perto)**: ao comer, jogadores num raio de 6 blocos também ganham o tempero com metade da duração. É bom para servidor e para o "cozinheiro do grupo".
    Como: em `CookedMeals.apply`, percorrer os jogadores próximos. Usa o `season()` que já existe.
11. **Temperos de mods de comida**: com Farmer's Delight, um Confortável (efeito `farmersdelight:comfort`). Com Croptopia ou Pam's, temperos ligados às tags deles.
    Como: só JSON com `requires_mod`, como o Nutritivo. É médio só por pesquisar os efeitos e as tags de cada mod.
12. **Picante Duplo (combo)**: um prato com Apimentado e Aquecido juntos ganha um bônus extra, como Força por mais tempo. Isso premia escolher temperos que combinam.
    Como: uma tabela de combos lida em `CookedMeals.apply`. É lógica nova, mas pequena.
13. **Afrodisíaco do Criador (cruzar)**: um tempero para comida de animal, como trigo ou cenoura dados aos bichos, que aumenta a chance de gêmeos. Liga a cozinha ao Criador.
    Como: marcar o item com `CookedFood` e ler em `HusbandryEvents` ao alimentar o animal. É um fluxo novo de "comida de bicho".

## Grandes
14. **Prateleira de temperos como itens**: os temperos viram itens (pimenta, sal, ervas) que você cultiva ou acha e põe na bancada junto com a comida. Os nós desbloqueiam quais você sabe usar. Isso dá economia de verdade para vender.
    Como: itens novos, uma receita especial de crafting e texturas. Muda o modelo atual, em que o tempero entra sozinho pelo nó.
15. **Escolher o tempero**: hoje o jogo pega os temperos automaticamente. Uma tela ou um atalho deixaria escolher quais 2 vão no próximo prato.
    Como: um estado no jogador, um pacote de rede e uma UI pequena (usar a skill `impeccable`). `CookedFood.pick` passaria a respeitar a escolha.
16. **Receitas assinadas**: um prato ★★★ com temperos guarda o nome do cozinheiro ("Pão Apimentado de Lesteoff"). Na loja dos aldeões ou em servidor, isso vira marca.
    Como: um campo `chef` no `CookedFood`, que entra no codec e no tooltip.

## Malucas
17. **Tempero Estelar**: só em noites de evento do céu (`SkyEvents`), cozinhar sob as estrelas gera um tempero raro que dá um efeito aleatório entre os desbloqueados, com duração ×3.
    Como: checar o `SkyEvent` ativo em `CookingEvents.mark`. Ícone com brilho próprio.
18. **Tempero Maldito (risco e recompensa)**: o prato tem 70% de chance de dar Força II e 30% de dar Náusea. É para quem gosta de apostar.
    Como: um tempero com dois efeitos e uma chance. A chance de acerto poderia subir com Sorte, o que encaixa no Chef de Sorte.
19. **Memória de sabor**: comer o mesmo tempero várias vezes seguidas diminui o efeito; variar a dieta dá bônus. Combina com mods de dieta como Spice of Life.
    Como: um contador por jogador do último tempero comido, guardado no `PlayerSkillState` ou num attachment.
20. **Banquete**: colocar 4 ou mais pratos temperados num bloco de mesa cria um banquete. Todos que comem dele ganham todos os temperos de uma vez.
    Como: bloco novo com block entity e modelo. É praticamente uma feature nova.

## Resumo
| # | Ideia | Esforço | Valor |
|---|---|---|---|
| 1 | Refrescante (Respiração Aquática) | P | alto |
| 2 | Leve (Velocidade) | P | médio |
| 3 | Adocicado (Pressa) | P | alto |
| 4 | Iluminado (Visão Noturna) | P | médio |
| 5 | Defumado (Resistência) | P | alto |
| 6 | Pena (Queda Lenta) | P | médio |
| 7 | Reconfortante II | P | baixo |
| 8 | Saboroso (XP ao comer) | M | alto |
| 9 | Conservado (mods de comida que estraga) | M | baixo |
| 10 | Partilhado (efeito no grupo) | M | alto |
| 11 | Temperos de mods de comida | M | médio |
| 12 | Combos de temperos | M | médio |
| 13 | Tempero para animais (Criador) | M | médio |
| 14 | Temperos como itens | G | alto |
| 15 | Escolher o tempero | G | alto |
| 16 | Receitas assinadas | G | médio |
| 17 | Tempero Estelar | M | alto |
| 18 | Tempero Maldito | P | médio |
| 19 | Memória de sabor | G | médio |
| 20 | Banquete | G | alto |
