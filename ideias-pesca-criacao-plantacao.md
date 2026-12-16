# Ideias: pesca, criação e plantação no setor Colono

Fonte: conversa desta sessão e código atual (`HarvestBonus`, `HusbandryEvents`, `Triggers`, `ModAttributes`, `Discoveries`, `StatsPanel`, temas em `skill_themes/colonist`). Gerado em 2026-12-09.

Direção pedida: o jogador **fica mais eficiente**. Do lado "algo meu", ficou só a Minha lavoura (6). Nada de estrela no item nem traço que vira tempero, que já é o sistema da comida. Nada de jogo dentro do jogo (sequências, desafios, minigames) e nada muito viajado.

Organizado por categoria. A numeração segue corrida para você escolher pelo número.

## Limites considerados
- O setor aceita no máximo 130 nós (cerca de 34 notáveis) e já tem 120. Várias ideias abaixo cabem como nível 2 de notáveis que já existem, ou como atributo nos menores, sem nó novo.
- Starcatcher, Stardew Fishing, Aquaculture e Harvest with Ease já trocam nós. Harvest with Ease já faz colheita com clique direito e replantio, então a ideia 1 precisa sumir com ele (`unless_mod`).
- Jogadores falsos (máquinas) ficam de fora, como já faz `BossRewards.isRealPlayer`.
- A Minha lavoura (6), em servidor, precisa respeitar proteção de área e não pode atrapalhar outros jogadores.
- Nó novo ganha ícone novo do Game_Icons_Net pelo `gerar_colono.py`; som novo é placeholder com `SoundEvent` próprio.

## Plantação

### Eficiência
1. **Colheita em área (P)**: colher uma planta madura com a enxada colhe também as maduras em volta, 3×3, e 5×5 no nível 2, e replanta tudo.
   Como: `HarvestBonus` já detecta planta madura quebrada por jogador real. Falta quebrar as vizinhas maduras, devolver uma semente para cada uma e replantar no estágio 0. Some com Harvest with Ease.
2. **Plantar em área (P)**: com sementes na mão, um clique em terra arada planta 3×3 de uma vez.
   Como: ouvinte de `PlayerInteractEvent.RightClickBlock` que gasta uma semente por bloco livre. Começa do zero, mas é pouco código.
3. **Terra que não amassa (P)**: pular ou cair na sua plantação não desfaz a terra arada.
   Como: o NeoForge tem `BlockEvent.FarmlandTrampleEvent`. Basta cancelar quando o jogador tem o nó.
4. **Crescimento perto de você (M)**: plantas num raio em volta de você crescem mais rápido enquanto você está por perto, trabalhando na fazenda.
   Como: `CropGrowEvent.Pre` do NeoForge deixa forçar o crescimento. Atributo `growth_aura` (raio e chance) lido ali, procurando o jogador com o nó mais perto. Precisa olhar o custo, porque o evento dispara muito.
5. **Plantação variada (M)**: culturas diferentes plantadas perto umas das outras rendem mais que uma monocultura. Os nós aumentam o raio que conta ou o bônus por tipo.
   Como: no mesmo ponto do `harvest_bonus`, contar os tipos de planta num raio pequeno e somar ao bônus. Sem marca e sem dado salvo.

### Algo meu
6. **Minha lavoura (M)**: a terra que você ara fica sua. Plantas na sua terra crescem um pouco mais rápido, mesmo com você longe, e outros jogadores não colhem antes do tempo.
   Como: anexo de chunk (`AttachmentType`) com as posições aradas por cada jogador, limpo quando o bloco deixa de ser terra arada. Usa o `CropGrowEvent.Pre` da ideia 4. A parte nova e mais cara é guardar as posições.

## Criação

### Eficiência
7. **Alimentar o grupo (P)**: dar comida a um animal alimenta também os iguais em volta, gastando um item por animal. Cruzar um curral inteiro vira um clique.
   Como: ouvinte de `PlayerInteractEvent.EntityInteract` que repete o `mobInteract` nos animais do mesmo tipo num raio, enquanto houver comida na mão.
8. **Filhote cresce rápido (P)**: os filhotes que você cruzou viram adultos mais cedo.
   Como: atributo novo lido em `HusbandryEvents` no `BabyEntitySpawnEvent`, que já age para o `offspring_bonus`. Basta encurtar a idade do filhote.
9. **Cruzar de novo mais cedo (P)**: os pais que você cruzou ficam prontos para cruzar de novo mais rápido.
    Como: no mesmo evento da ideia 8, encurtar a espera dos dois pais.
10. **Mais lã e mais leite (P)**: tosquiar e ordenhar rende mais.
    Como: atributo `animal_yield` num ouvinte de `PlayerInteractEvent.EntityInteract` (tesoura na ovelha, balde na vaca).
11. **Atrair de longe (M)**: com a comida do animal na mão, ele te segue de mais longe, e no nível 2 os iguais em volta vêm junto. Juntar o rebanho fica fácil.
    Como: o alcance vem da meta de seguir comida de cada animal. Precisa de um mixin pequeno nessa meta para ler um atributo do jogador.

## Pesca

### Eficiência
12. **Pesca dupla (P)**: chance de vir mais um item a cada pescaria.
    Como: atributo `catch_bonus` no `ItemFishedEvent` que `HusbandryEvents` já escuta, como o `harvest_bonus` faz na colheita.
13. **Isca rápida (P)**: o peixe morde mais cedo.
    Como: atributo `lure_speed`. O tempo de espera fica num campo privado do anzol, então precisa de um mixin pequeno em `FishingHook`. Com Starcatcher ou Stardew Fishing, conferir se o mod não troca esse tempo.
14. **Vara que não gasta (P)**: a vara perde durabilidade com menos frequência.
    Como: a árvore já tem o stat Preservação de Ferramentas no `StatsPanel`. Basta conferir se ele já vale para a vara e, se não valer, ligar no `ItemFishedEvent`.
15. **Peixe já limpo (P)**: o peixe pescado vem assado, pronto para comer.
    Como: no `ItemFishedEvent`, trocar o peixe cru pela receita de forno dele (`RecipeManager`). Combina com a comida: o peixe assado recebe o tempero Refrescante na hora.
16. **Lugar e hora certos (M)**: chuva, noite, oceano e rio dão bônus diferentes, e os nós te especializam, como "pescador da chuva" (mais peixe na chuva) ou "pescador do mar" (mais tesouro no oceano).
    Como: condições novas (`raining`, `in_biome_tag`) no formato de `food_level_at_least`, usadas em `conditional_attribute` com `catch_bonus` e Sorte. Quase tudo é JSON depois das condições.

## Resumo
| # | Categoria | Ideia | Tipo | Esforço | Valor |
|---|---|---|---|---|---|
| 1 | Plantação | Colheita em área | eficiência | P | alto |
| 2 | Plantação | Plantar em área | eficiência | P | alto |
| 3 | Plantação | Terra que não amassa | eficiência | P | médio |
| 4 | Plantação | Crescimento perto de você | eficiência | M | alto |
| 5 | Plantação | Plantação variada | eficiência | M | médio |
| 6 | Plantação | Minha lavoura | algo meu | M | alto |
| 7 | Criação | Alimentar o grupo | eficiência | P | alto |
| 8 | Criação | Filhote cresce rápido | eficiência | P | alto |
| 9 | Criação | Cruzar de novo mais cedo | eficiência | P | médio |
| 10 | Criação | Mais lã e mais leite | eficiência | P | médio |
| 11 | Criação | Atrair de longe | eficiência | M | médio |
| 12 | Pesca | Pesca dupla | eficiência | P | alto |
| 13 | Pesca | Isca rápida | eficiência | P | alto |
| 14 | Pesca | Vara que não gasta | eficiência | P | médio |
| 15 | Pesca | Peixe já limpo | eficiência | P | médio |
| 16 | Pesca | Lugar e hora certos | eficiência | M | médio |
