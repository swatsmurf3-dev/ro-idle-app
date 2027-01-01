# Historial del cliente del juego

Lo más nuevo arriba. Lo escribe herramientas/cliente-del-juego.py.

## 2027-01-01 20:09 UTC · cliente 2.0.0-20270101143301 · wiki bd5b5eb87c

- Acciones (acao) nuevas: para-vender
- Tipos de mensaje nuevos: especie, familias, para-vender, segunda
- Wiki, cuántos hay: monstros 457 → 458
- Motor del juego: contenido 296, rev 0a1d51d9e2 (antes: contenido 295, rev b01f16bf48). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.
- Código del motor (`wiki/motor.js`): rev c8c0c12573 (antes: d1de0a3b77).
- Nota de parche nueva: Atualização 01/01/2027 - 1.3.0. Quests de Chapéus liberadas às 10h00, ajuste na Fúria do Mestre Taekwon, card do jogador em cima do nome clicado, compra no Mercado confirmada no chat e aviso no botão Mais do menu.
- Archivos extra que cambiaron: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.576 ítems); `datos/classes-dos-itens.json` (qué clases usan cada ítem: 978 ítems); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 24.992 frases y 3.656 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 21.822 frases y 3.309 modelos); `wiki/exemplos.json` (los personajes de ejemplo del motor: 4 personajes); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código c8c0c12573, datos 0a1d51d9e2); `novidades/ultima.json` (la última nota de parche: 1.3.0 del 2027-01-01).

## 2026-12-31 20:00 UTC · cliente 2.0.0-20261231115507 · wiki 54fb3170e2

- Paquetes del servidor (ZC) nuevos: RAGIDLE_DEVIL_SQUARE (4152), RAGIDLE_ESTILISTA (4161)
- Paquetes del cliente (CZ) nuevos: RAGIDLE_DEVIL_SQUARE (4151), RAGIDLE_ESTILISTA (4160)
- Acciones (acao) nuevas: apagar, aplicar, carregando, guardar, pronto
- Tipos de mensaje nuevos: esperar, guardados, primeiro-deposito
- Motor del juego: contenido 295, rev b01f16bf48 (antes: contenido 292, rev ce48e47327). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.
- Código del motor (`wiki/motor.js`): rev d1de0a3b77 (antes: 55d90d2384).
- Nota de parche nueva: Atualização 31/12/2026 - 1.2.14. +20% de chance de drop por 30 minutos ao votar no Top Idle, buffs para Carta Cãibra, Arquimago, Super Aprendiz e Desordeiro, ajustes na Runa de Defesa e nos Conjuntos I a III do Éden, novas runas de Penetração em armas, correções no Bot (músicas, clique em itens e Destruidor de Almas), card do jogador no chat, janela de ausência só acima de 1 hora, chances nas Caixas da Temporada, Selo de Runa e tickets das Praças fora do limite de RO Cash do Armazém da Família, Histórico do Mercado com cartas e runas e +20% no primeiro depósito para contas novas.
- Archivos extra que cambiaron: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.576 ítems); `datos/classes-dos-itens.json` (qué clases usan cada ítem: 978 ítems); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 24.924 frases y 3.613 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 21.749 frases y 3.266 modelos); `wiki/exemplos.json` (los personajes de ejemplo del motor: 4 personajes); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código d1de0a3b77, datos b01f16bf48); `novidades/ultima.json` (la última nota de parche: 1.2.14 del 2026-12-31).

## 2026-12-30 19:45 UTC · cliente 2.0.0-20261230115506 · wiki 4f8cc746a1

- Acciones (acao) nuevas: cacar-monstro, classico, desmontar, fazer, guilda-sem-senha, oi, onde, passo, ver-chapeu, ver-grupo
- Tipos de mensaje nuevos: abra, bot, classico, entregar, espera, fazer, feito, lendario, outro, pedido, sorte, troca
- Tipos de mensaje que ya no están: reroll, saiu
- Código del motor (`wiki/motor.js`): rev 55d90d2384 (antes: 137674d7b8).
- Nota de parche nueva: Atualização 30/12/2026 - 1.2.13. Bônus maiores e Bênção da Fortuna na Torre sem Fim, buffs para Ninja, Cigana e Desordeiro, busca e entrada fácil no Localizador de Grupos, ajustes no Bot ("Em mim" e duetos), no Codex e nas Trocas, volta do Covil direto para a caça, Mudança Elemental do Professor em Thanatos e melhorias na interface e na Wiki.
- Archivos extra que cambiaron: `i18n/es/catalogo.json` (la traducción oficial del juego al español: 24.562 frases y 3.577 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 21.385 frases y 3.230 modelos); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código 55d90d2384, datos ce48e47327); `novidades/ultima.json` (la última nota de parche: 1.2.13 del 2026-12-30).

## 2026-12-29 20:13 UTC · cliente 2.0.0-20261229155622 · wiki deb4ebd0b7

- Paquetes del servidor (ZC) nuevos: RAGIDLE_DESPERTAR_ESTADO (4145), RAGIDLE_DESPERTAR_RESULTADO (4148)
- Paquetes del cliente (CZ) nuevos: RAGIDLE_DESPERTAR_ABRE (4144), RAGIDLE_DESPERTAR_FAZ (4146), RAGIDLE_DESPERTAR_RUNAS (4149), RAGIDLE_DESPERTAR_TROCA (4147)
- Tipos de mensaje nuevos: Material, base, despertar, painel, reroll, saiu
- Motor del juego: contenido 292, rev ce48e47327 (antes: contenido 291, rev aeb2bef7e8). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.
- Código del motor (`wiki/motor.js`): rev 137674d7b8 (antes: de31cec748).
- Nota de parche nueva: Atualização 29/12/2026 - 1.2.12. Invocar outro MVP ou voltar direto para Prontera na Sala de MVP, ajuste no Sifão de Alma do Professor, correções em recompensas e no Correio e menos travadas durante o jogo.
- Archivos extra que cambiaron: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.570 ítems); `datos/classes-dos-itens.json` (qué clases usan cada ítem: 976 ítems); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 24.335 frases y 3.535 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 21.155 frases y 3.188 modelos); `wiki/exemplos.json` (los personajes de ejemplo del motor: 4 personajes); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código 137674d7b8, datos ce48e47327); `novidades/ultima.json` (la última nota de parche: 1.2.12 del 2026-12-29).

## 2026-12-28 22:46 UTC · cliente 2.0.0-20261228122103 · wiki 85f0280f01

- Acciones (acao) nuevas: ordem
- Tipos de mensaje nuevos: confirmacao, janela, pausa
- Wiki, cuántos hay: itens 1825 → 1828, sistemas 27 → 28
- Sistemas nuevos: Covil de Natal
- Motor del juego: contenido 291, rev aeb2bef7e8 (antes: contenido 289, rev e9d281c20a). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.
- Código del motor (`wiki/motor.js`): rev de31cec748 (antes: e3cd16511e).
- Nota de parche nueva: Atualização 28/12/2026 - 1.2.11. Abriu hoje o Covil de Natal (ondas cheias de monstros na Fábrica de Brinquedos, Antônio, Celine Kimi, chance de Carta Poring Noel nas 2 primeiras lutas grátis do dia e 70 Sinos por vitória), além de Kunais novas no Mestre de Munições, GRF Chão Preto nas Praças e instâncias, comandos de Bot para o líder do Grupo e correções no Ressuscitar, Carrinho e HUD.
- Notas de parche corregidas: 1.2.10.
- Archivos extra que cambiaron: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.545 ítems); `datos/classes-dos-itens.json` (qué clases usan cada ítem: 964 ítems); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 24.208 frases y 3.502 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 21.066 frases y 3.155 modelos); `wiki/exemplos.json` (los personajes de ejemplo del motor: 4 personajes); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código de31cec748, datos aeb2bef7e8); `novidades/ultima.json` (la última nota de parche: 1.2.11 del 2026-12-28).

## 2026-12-27 13:42 UTC · cliente 2.0.0-20261227115506 · wiki a2775fd611

- Acciones (acao) nuevas: abrir-janela, convite, covil-aceitar, covil-cancelar, covil-entrar, covil-fila-entrar, covil-fila-perguntar, covil-fila-sair, covil-iniciar, covil-parar-procura, covil-pergunta-entrar, covil-pergunta-nao, covil-procura-abrir, covil-procura-desistir, covil-procurar, covil-recusar, covil-resgatar-antonio, covil-sair-do-grupo, covil-vez-entrar, covil-vez-nao, covil-voltar-para-luta, encontrado, fechado, iniciar-jornada, lider, novas-missoes, paga, procurando, procurando-sem-sala, receber-prontas, vez
- Tipos de mensaje nuevos: conjunto, pronto, valor
- Nota de parche nueva: Atualização 26/12/2026 - 1.2.9. HUD Clássica opcional e salvamento de layout no PC, Temporada e janelas do jogo renovadas, ficha única do item com comparação, ícones nos balões dos NPCs e correção no Cristal Filosofal.
- Nota de parche nueva: Atualização 27/12/2026 - 1.2.10. GRF Chão Preto nas configurações de vídeo, HUD nova no PC e no celular, correções na HUD Clássica, ajuste de Furto e Afanar no Bot, fila da Torre sem Fim mais precisa, mais fluidez no celular, melhorias de relatos de jogadores, buffs de Choque de Carrinho e Impacto de Tyr e balanceamento contra os MVPs dos mapas de caça.
- Archivos extra que cambiaron: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.521 ítems); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 24.079 frases y 3.483 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 20.909 frases y 3.137 modelos); `novidades/ultima.json` (la última nota de parche: 1.2.10 del 2026-12-27).

## 2026-12-27 06:06 UTC · cliente 2.0.0-20261227024648 · wiki 9d7ae0d4ca

- Tipos de mensaje nuevos: caixa, iniciar, tamanho
- Archivos extra que cambiaron: `i18n/es/catalogo.json` (la traducción oficial del juego al español: 23.776 frases y 3.408 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 20.596 frases y 3.061 modelos).

## 2026-12-26 13:30 UTC · cliente 2.0.0-20261226115505 · wiki 9d7ae0d4ca

- Wiki, cuántos hay: itens 1823 → 1825
- Nota de parche nueva: Atualização 26/12/2026 - 1.2.8. União Solar, Lunar e Estelar e Punho Supremo de Asura no Bot, Boné do 1º Mês liberado para trocar e vender, materiais do Contrato extra de Natal após o limite do dia, ordem por quantidade e peso no Armazém e mais correções.
- Archivos extra que cambiaron: `i18n/es/catalogo.json` (la traducción oficial del juego al español: 23.718 frases y 3.378 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 20.530 frases y 3.030 modelos); `novidades/ultima.json` (la última nota de parche: 1.2.8 del 2026-12-26).

## 2026-12-25 18:52 UTC · cliente 2.0.0-20261225115505 · wiki 39932b2c66

- Acciones (acao) nuevas: arvore-entregar, arvore-resgatar, cartas-de-novo, cartas-fechar, da-familia, recompra-lista, recomprar
- Tipos de mensaje nuevos: resgatado, rmt
- Motor del juego: contenido 289, rev e9d281c20a (antes: contenido 288, rev da5165f80b). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.
- Código del motor (`wiki/motor.js`): rev e3cd16511e (antes: 42e298abc4).
- Nota de parche nueva: Atualização 25/12/2026 - 1.2.7. Bot de suporte que fica distante, reset do Codex, Cartas do Papai Noel, itens novos de Natal, recompra no NPC, filtro de runas no Armazém e na Mochila e mais opções para o Bot e para o grupo.
- Notas de parche corregidas: 1.2.6.
- Archivos extra que cambiaron: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.521 ítems); `datos/classes-dos-itens.json` (qué clases usan cada ítem: 951 ítems); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 23.708 frases y 3.370 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 20.520 frases y 3.022 modelos); `wiki/exemplos.json` (los personajes de ejemplo del motor: 4 personajes); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código e3cd16511e, datos e9d281c20a); `novidades/ultima.json` (la última nota de parche: 1.2.7 del 2026-12-25).

## 2026-12-24 19:00 UTC · cliente 2.0.0-20261224115506 · wiki 7848f748c0

- Tipos de mensaje nuevos: AJUSTE, COMPRA, TROCA, VENDA
- Wiki, cuántos hay: itens 1822 → 1823, sistemas 26 → 27
- Sistemas nuevos: Comandos do chat
- Preguntas frecuentes nuevas: mudei-o-bot; sono-em-grupo
- Motor del juego: contenido 288, rev da5165f80b (antes: contenido 287, rev 20ece209a5). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.
- Código del motor (`wiki/motor.js`): rev 42e298abc4 (antes: 62d8ee43b7).
- Nota de parche nueva: Atualização 24/12/2026 - 1.2.6. Mercado mais fácil de usar, buffs para Espiritualista, Paladino e Justiceiro, Bot com mais opções, mais EXP dormindo para o tanque do grupo, Carta Poring Noel e telas novas no celular.
- Archivos extra que cambiaron: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.521 ítems); `datos/classes-dos-itens.json` (qué clases usan cada ítem: 952 ítems); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 23.569 frases y 3.334 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 20.380 frases y 2.984 modelos); `wiki/exemplos.json` (los personajes de ejemplo del motor: 4 personajes); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código 42e298abc4, datos da5165f80b); `novidades/ultima.json` (la última nota de parche: 1.2.6 del 2026-12-24).

## 2026-12-23 14:07 UTC · cliente 2.0.0-20261223121648 · wiki 8ea49237ed

- Tipos de mensaje nuevos: carta-mvp, comunidade
- Wiki, cuántos hay: comunidade 0 → 45
- Código del motor (`wiki/motor.js`): rev 62d8ee43b7 (antes: 196a05d24e).
- Nota de parche nueva: Atualização 23/12/2026 - 1.2.5. Algoz AA e outras classes mais fortes, Ajudar na Torre sem Fim, tela mais arrumada no PC e Menu novo no celular, aviso na tela para carta de MVP, histórico e aviso de retirada no Armazém da Família, resgate do Passe VIP da Temporada 1 e Presente da Família com qualquer RO Cash.
- Notas de parche corregidas: 1.1.18.
- Archivos extra que cambiaron: `i18n/es/catalogo.json` (la traducción oficial del juego al español: 23.459 frases y 3.268 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 20.221 frases y 2.914 modelos); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código 62d8ee43b7, datos 20ece209a5); `novidades/ultima.json` (la última nota de parche: 1.2.5 del 2026-12-23).

## 2026-12-22 14:25 UTC · cliente 2.0.0-20261222115507 · wiki 8fd430e30d

- Acciones (acao) nuevas: fabricado, fabricar, resgatar-colecao
- Tipos de mensaje nuevos: solta, tema
- Wiki, cuántos hay: itens 1815 → 1822, mapas 279 → 287
- Sistemas nuevos: Chapéus de quest
- Preguntas frecuentes nuevas: lealdade-do-homunculo
- Motor del juego: contenido 287, rev 20ece209a5 (antes: contenido 283, rev 99d9b7d5f7). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.
- Código del motor (`wiki/motor.js`): rev 196a05d24e (antes: 5d7d21c79e).
- Nota de parche nueva: Atualização 22/12/2026 - 1.2.4. MVPs de campo com muito mais vida, ajustes de classes, rodízio semanal na Praça de MVP, runas na arma forjada e a Oficina do Natal.
- Archivos extra que cambiaron: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.520 ítems); `datos/classes-dos-itens.json` (qué clases usan cada ítem: 952 ítems); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 23.391 frases y 3.246 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 20.144 frases y 2.889 modelos); `wiki/exemplos.json` (los personajes de ejemplo del motor: 4 personajes); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código 196a05d24e, datos 20ece209a5); `novidades/ultima.json` (la última nota de parche: 1.2.4 del 2026-12-22).

## 2026-12-21 15:52 UTC · cliente 2.0.0-20261221122313 · wiki 97b9d15f2d

- Wiki, cuántos hay: itens 1821 → 1815, mapas 287 → 279
- Código del motor (`wiki/motor.js`): rev 5d7d21c79e (antes: b79f4389fa).
- Nota de parche nueva: Atualização 21/12/2026 - 1.2.3. A Temporada 2 Primavera de Alfheim começa hoje, os avisos de MVP vivo voltaram com pré-aviso de 5 minutos, e já dá para recuperar de graça os dias perdidos do Natal.
- Archivos extra que cambiaron: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.514 ítems); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 23.223 frases y 3.209 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 19.986 frases y 2.851 modelos); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código 5d7d21c79e, datos 99d9b7d5f7); `novidades/ultima.json` (la última nota de parche: 1.2.3 del 2026-12-21).

## 2026-12-20 12:40 UTC · cliente 2.0.0-20261220115505 · wiki ea90a089b5

- Paquetes del servidor (ZC) nuevos: RAGIDLE_CHAPELEIROS (4154), RAGIDLE_GUIA_CHAPEUS (4141)
- Paquetes del cliente (CZ) nuevos: RAGIDLE_GUIA_CHAPEUS (4140)
- Acciones (acao) nuevas: ir-costureira
- Tipos de mensaje nuevos: evento, fios, natal, pacote, retalhos, temporada
- Motor del juego: contenido 283, rev 99d9b7d5f7 (antes: contenido 281, rev 3393632709). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.
- Código del motor (`wiki/motor.js`): rev b79f4389fa (antes: 285b916034).
- Archivos extra que cambiaron: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.518 ítems); `datos/classes-dos-itens.json` (qué clases usan cada ítem: 951 ítems); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 23.195 frases y 3.205 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 19.958 frases y 2.847 modelos); `wiki/exemplos.json` (los personajes de ejemplo del motor: 4 personajes); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código b79f4389fa, datos 99d9b7d5f7).

## 2026-12-19 12:35 UTC · cliente 2.0.0-20261219115506 · wiki 8406224ead

- Acciones (acao) nuevas: especial-upgrade-cash, especial-upgrade-gerar
- Nota de parche nueva: Patch Notes 1.2.2.
- Archivos extra que cambiaron: `i18n/es/catalogo.json` (la traducción oficial del juego al español: 23.017 frases y 3.201 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 19.771 frases y 2.843 modelos); `novidades/ultima.json` (la última nota de parche: 1.2.2 del 2026-12-19).

## 2026-12-19 05:29 UTC · cliente 2.0.0-20261219011734 · wiki d13375ce9a

- Paquetes del cliente (CZ) nuevos: RAGIDLE_CONFIRMAR (4050), RAGIDLE_GRUPO_ACAO (4043), RAGIDLE_PEDIR_GRUPO (4045)
- Wiki, cuántos hay: sistemas 25 → 26
- Sistemas nuevos: Natal 2026: O Natal Perdido de Lutie
- Motor del juego: contenido 281, rev 3393632709 (antes: contenido 279, rev 91827d9fe2). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.
- Código del motor (`wiki/motor.js`): rev 285b916034 (antes: 0aaa8c1f24).
- Nota de parche nueva: Patch Notes 1.2.1: Catalisador de Runa melhorado. Catalisador de Runa com Lendária garantida na 25ª lapidação, e devolução de todos os Catalisadores já usados.
- Archivos extra que cambiaron: `i18n/es/catalogo.json` (la traducción oficial del juego al español: 22.998 frases y 3.190 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 19.752 frases y 2.832 modelos); `wiki/exemplos.json` (los personajes de ejemplo del motor: 4 personajes); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código 285b916034, datos 3393632709); `novidades/ultima.json` (la última nota de parche: 1.2.1 del 2026-12-18).

## 2026-12-18 22:13 UTC · cliente 2.0.0-20261218151453 · wiki 858f562d4e

- Sin cambios en lo que se compara (paquetes, acciones, tipos, atributos del Codex, conteos, guías, novedades y notas, también las del servidor).

## 2026-12-18 13:04 UTC · cliente 2.0.0-20261218120758 · wiki 858f562d4e

- Acciones (acao) nuevas: especial-cash, ir-cacar, resgatar-tudo
- Tipos de mensaje nuevos: aba, bloco, data, natal-pacotes-anuncio
- Motor del juego: contenido 279, rev 91827d9fe2 (antes: contenido 278, rev e20410f98f). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.
- Código del motor (`wiki/motor.js`): rev 0aaa8c1f24 (antes: 2e4bce20b5).
- Nota de parche nueva: O Natal Perdido de Lutie - 1.2.0. O Natal Perdido de Lutie abre hoje, 18/12, às 18:00 (Brasília) e vai até 03/01.
- Archivos extra que cambiaron: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.388 ítems); `datos/classes-dos-itens.json` (qué clases usan cada ítem: 942 ítems); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 22.983 frases y 3.189 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 19.737 frases y 2.831 modelos); `wiki/exemplos.json` (los personajes de ejemplo del motor: 4 personajes); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código 0aaa8c1f24, datos 91827d9fe2); `novidades/ultima.json` (la última nota de parche: 1.2.0 del 2026-12-18).

## 2026-12-18 05:39 UTC · cliente 2.0.0-20261218034611 · wiki 5e9075e29c

- Sin cambios en lo que se compara (paquetes, acciones, tipos, atributos del Codex, conteos, guías, novedades y notas, también las del servidor).

## 2026-12-17 13:31 UTC · cliente 2.0.0-20261217115505 · wiki 5e9075e29c

- Acciones (acao) nuevas: costureira-fechar, especial-estado, especial-gerar, especial-status, estrela, media
- Tipos de mensaje nuevos: costureira, costureira-fora, costureira-resultado, especial, fio
- Sistemas nuevos: Costureira
- Preguntas frecuentes nuevas: efeitos-na-morte; reuso-de-item-de-efeito
- Motor del juego: contenido 278, rev e20410f98f (antes: contenido 276, rev 8f2ff34d74). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.
- Código del motor (`wiki/motor.js`): rev 2e4bce20b5 (antes: 60637510fa).
- Nota de parche nueva: Atualização 17/12/2026 - 1.1.19. Morrer na Torre sem Fim não custa mais EXP, e o efeito de comida e de buff de item agora fica depois da morte.
- Archivos extra que cambiaron: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.379 ítems); `datos/classes-dos-itens.json` (qué clases usan cada ítem: 934 ítems); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 22.327 frases y 2.988 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 19.179 frases y 2.653 modelos); `wiki/exemplos.json` (los personajes de ejemplo del motor: 4 personajes); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código 2e4bce20b5, datos e20410f98f); `novidades/ultima.json` (la última nota de parche: 1.1.19 del 2026-12-17).

## 2026-12-16 21:16 UTC · cliente 2.0.0-20261216133412 · wiki bb1873e9e7

- Paquetes del cliente (CZ) nuevos: RAGIDLE_OFICINA_FECHA (4155)
- Acciones (acao) nuevas: lapidar, vitrine
- Tipos de mensaje nuevos: peca
- Wiki, cuántos hay: itens 1819 → 1821, monstros 456 → 457
- Sistemas nuevos: Álbum de Fantasias
- Motor del juego: contenido 276, rev 8f2ff34d74 (antes: contenido 274, rev ec6b3e88c8). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.
- Código del motor (`wiki/motor.js`): rev 60637510fa (antes: ba8938f704).
- Nota de parche nueva: Atualização 16/12/2026 - 1.1.18. Encontrar grupo na Torre sem Fim: escolha seu papel e o jogo monta o grupo de 4, agora com 50 salas ao mesmo tempo para a fila ser zero ou mínima.
- Notas de parche corregidas: 1.0.1, 1.0.2, 1.0.3, 1.0.4, 1.0.5, 1.0.6, 1.0.7, 1.0.8, 1.0.9, 1.0.10, 1.0.11, 1.0.12, 1.1.0, 1.1.1, 1.1.2, 1.1.3, 1.1.4, 1.1.5, 1.1.6, 1.1.7, 1.1.8, 1.1.9, 1.1.10, 1.1.11, 1.1.12, 1.1.13, 1.1.14, 1.1.15, 1.1.16, 1.1.17.
- Archivos extra que cambiaron: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.326 ítems); `datos/classes-dos-itens.json` (qué clases usan cada ítem: 934 ítems); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 22.163 frases y 2.962 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 19.015 frases y 2.627 modelos); `wiki/exemplos.json` (los personajes de ejemplo del motor: 4 personajes); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código 60637510fa, datos 8f2ff34d74); `novidades/ultima.json` (la última nota de parche: 1.1.18 del 2026-12-16).

## 2026-12-15 14:13 UTC · cliente 2.0.0-20261215132400 · wiki bdda8a51fa

- Motor del juego: contenido 274, rev ec6b3e88c8 (antes: contenido 273, rev b702269023). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.
- Código del motor (`wiki/motor.js`): rev ba8938f704 (antes: 11ea5eb585).
- Nota de parche nueva: Atualização 14/12/2026 - 1.1.15. Corrigimos a luta que quebrava quando uma magia de monstro voltava nele e esclarecemos o texto do aluguel de munição na loja.
- Nota de parche nueva: Atualização 14/12/2026 - 1.1.16. A Torre sem Fim abre para todos! Junte um grupo de 4, suba 50 andares com um MVP a cada 5 e escolha o Nível de Ameaça para ganhar mais EXP e drop.
- Nota de parche nueva: Atualização 15/12/2026 - 1.1.17. Torre sem Fim com 50 salas ao mesmo tempo, para a fila ser zero ou mínima, e menos drop em itens de 6 monstros (Grifo, Incubus, Succubus, Violinista, Mavka e Senhora do Conforto).
- Notas de parche corregidas: 1.0.1, 1.0.2, 1.0.3, 1.0.4, 1.0.5, 1.0.6, 1.0.7, 1.0.8, 1.0.9, 1.0.10, 1.0.11, 1.0.12, 1.1.0, 1.1.1, 1.1.2, 1.1.3, 1.1.4, 1.1.5, 1.1.6, 1.1.7, 1.1.8, 1.1.9, 1.1.10, 1.1.11, 1.1.12, 1.1.13, 1.1.14.
- Archivos extra que cambiaron: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.325 ítems); `datos/classes-dos-itens.json` (qué clases usan cada ítem: 934 ítems); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 21.970 frases y 2.944 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 18.830 frases y 2.611 modelos); `wiki/exemplos.json` (los personajes de ejemplo del motor: 4 personajes); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código ba8938f704, datos ec6b3e88c8); `novidades/ultima.json` (la última nota de parche: 1.1.17 del 2026-12-15).

## 2026-12-14 14:35 UTC · cliente 2.0.0-20261214141005 · wiki 1d7ddfb014

- Acciones (acao) nuevas: encerrar-subida, fila, janela-fechada
- Tipos de mensaje nuevos: fila, fila-fim, limitado
- Nota de parche nueva: Atualização 14/12/2026 - 1.1.14. O Cofre da Cidade ganha meta nova e bônus de cartas para quem doa, o valor de venda de alguns itens foi ajustado e Moscovia entra na aba Cidades.
- Archivos extra que cambiaron: `i18n/es/catalogo.json` (la traducción oficial del juego al español: 21.970 frases y 2.944 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 18.830 frases y 2.611 modelos); `novidades/ultima.json` (la última nota de parche: 1.1.14 del 2026-12-14).

## 2026-12-14 05:26 UTC · cliente 2.0.0-20261213115504 · wiki 1d7ddfb014

- Archivos que ahora también se copian: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.325 ítems); `datos/classes-dos-itens.json` (qué clases usan cada ítem: 934 ítems); `datos/areas-de-skill.json` (las áreas de las habilidades: 39 habilidades); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 21.903 frases y 2.933 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 18.761 frases y 2.599 modelos); `wiki/exemplos.json` (los personajes de ejemplo del motor: 4 personajes); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código 11ea5eb585, datos b702269023); `novidades/ultima.json` (la última nota de parche: 1.1.13 del 2026-12-12).

## 2026-12-13 21:59 UTC · cliente 2.0.0-20261213115504 · wiki 1d7ddfb014

- Paquetes del servidor (ZC) nuevos: RAGIDLE_FANTASIAS (4139), RAGIDLE_OFICINA_ABRE (4135), RAGIDLE_OFICINA_RESULTADO (4136)
- Paquetes del cliente (CZ) nuevos: RAGIDLE_FANTASIAS (4138), RAGIDLE_OFICINA_FAZ (4134)
- Tipos de mensaje nuevos: confirmar
- Wiki, cuántos hay: mapas 279 → 287
- Motor del juego: contenido 273, rev b702269023 (antes: contenido 271, rev 6409383d6f). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.
- Notas de parche del servidor (`novidades/notas.json`): 26, la última 1.1.13 del 2026-12-12. La pestaña de novedades del juego las lee de ahí; las de la wiki se quedaron en septiembre.

## 2026-12-13 04:43 UTC · cliente 2.0.0-20261212125550 · wiki a7174a5621

- Acciones (acao) nuevas: torre-resgatar-bau
- Motor del juego: contenido 271, rev 6409383d6f (antes: contenido 270, rev 778da768bf). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.

## 2026-12-12 09:48 UTC · cliente 2.0.0-20261211164806 · wiki 1be126b1fd

- Motor del juego: contenido 270, rev 778da768bf (antes: contenido 267, rev 8746de6231). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.

## 2026-12-11 15:27 UTC · cliente 2.0.0-20261211115505 · wiki 572d225566

- Acciones (acao) nuevas: torre-resgatar, torre-resgatar-todos
- Tipos de mensaje nuevos: demorando, goma, ouro, ticket, tv-recusa, tv-vagas, zeny
- Wiki, cuántos hay: sistemas 24 → 25
- Sistemas nuevos: Torre sem Fim

## 2026-12-10 23:12 UTC · cliente 2.0.0-20261210131100 · wiki 373468e41f

- Wiki, cuántos hay: itens 1817 → 1819
- Motor del juego: contenido 267, rev 8746de6231 (antes: contenido 265, rev b4ecede80c). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.

## 2026-12-10 03:23 UTC · cliente 2.0.0-20261209155406 · wiki 803757ddab

- Sin cambios en lo que se compara (paquetes, acciones, tipos, atributos del Codex, conteos, guías, novedades y notas).

## 2026-12-09 11:44 UTC · cliente 2.0.0-20261209112255 · wiki 803757ddab

- Paquetes del servidor (ZC) nuevos: RAGIDLE_DESPENSA (4157)
- Paquetes del cliente (CZ) nuevos: RAGIDLE_DESPENSA (4156)
- Wiki, cuántos hay: itens 1811 → 1817, sistemas 23 → 24
- Sistemas nuevos: Ressonância do Homúnculo
- Motor del juego: contenido 265, rev b4ecede80c (antes: contenido 254, rev 807ae0745e). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.

## 2026-12-08 18:51 UTC · cliente 2.0.0-20261208123638 · wiki cbcdd69175

- Wiki, cuántos hay: itens 1815 → 1811

## 2026-12-08 02:22 UTC · cliente 2.0.0-20261207163956 · wiki a3f2db7d29

- Motor del juego: contenido 254, rev 807ae0745e (antes: contenido 252, rev d0f4066ff7). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.

## 2026-12-06 20:44 UTC · cliente 2.0.0-20261206131747 · wiki 76c440648c

- Paquetes del servidor (ZC) nuevos: RAGIDLE_MEDIDOR (4159)
- Paquetes del cliente (CZ) nuevos: RAGIDLE_MEDIDOR (4158)
- Acciones (acao) nuevas: resetar
- Tipos de mensaje nuevos: inteiro, reset
- Wiki, cuántos hay: itens 1814 → 1815
- Motor del juego: contenido 252, rev d0f4066ff7 (antes: contenido 251, rev 804c1214c6). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.

## 2026-12-05 20:44 UTC · cliente 2.0.0-20261205163039 · wiki 8408ce5c11

- Sin cambios en lo que se compara (paquetes, acciones, tipos, atributos del Codex, conteos, guías, novedades y notas).

## 2026-12-04 21:02 UTC · cliente 2.0.0-20261204130337 · wiki 5b00c08dae

- Sin cambios en lo que se compara (paquetes, acciones, tipos, atributos del Codex, conteos, guías, novedades y notas).

## 2026-12-04 08:04 UTC · cliente 2.0.0-20261203195505 · wiki 5b00c08dae

- Paquetes del servidor (ZC) nuevos: RAGIDLE_ARMAZEM_LOTE (4133), RAGIDLE_TORRE (4131)
- Paquetes del cliente (CZ) nuevos: RAGIDLE_ARMAZEM_LOTE (4132), RAGIDLE_TORRE (4130)
- Acciones (acao) nuevas: canais-do-chat, canal-do-chat, desmoderar, moderar, motivos, responder, torre
- Tipos de mensaje nuevos: banimento, info, motivos, nome, voltar
- Wiki, cuántos hay: builds 28 → 33, guias 17 → 18, itens 1738 → 1814, montagens 84 → 99, sistemas 22 → 23
- Guías nuevas: Conjuração e DEX
- Sistemas nuevos: Culinária
- Motor del juego: contenido 251, rev 804c1214c6 (antes: contenido 249, rev 22d2884940). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.

## 2026-12-03 07:54 UTC · cliente 2.0.0-20261202115504 · wiki 58c55c68f5

- Wiki, cuántos hay: guias 16 → 17, sistemas 19 → 22
- Guías nuevas: Poções
- Sistemas nuevos: Cofre da Cidade; Família e Armazém da Família; Álbum de Cartas
- Motor del juego: contenido 249, rev 22d2884940 (antes: contenido 247, rev f06d702fac). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.

## 2026-12-02 03:09 UTC · cliente 2.0.0-20261202004702 · wiki d56eb99349

- Paquetes del servidor (ZC) nuevos: RAGIDLE_COFRE (4129)
- Paquetes del cliente (CZ) nuevos: RAGIDLE_COFRE (4128)
- Acciones (acao) nuevas: aguardando, anonimo, doar, indisponivel, ranking, selo, semRodada
- Tipos de mensaje nuevos: armazem, ranking, topo

## 2026-12-01 02:44 UTC · cliente 2.0.0-20261130115505 · wiki 420072a827

- Acciones (acao) nuevas: aberta, cedo, fechada, sem-rastro
- Wiki, cuántos hay: builds 27 → 28, montagens 81 → 84
- Motor del juego: contenido 247, rev f06d702fac (antes: contenido 246, rev 3005ec7a23). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.

## 2026-11-29 20:43 UTC · cliente 2.0.0-20261129115511 · wiki b6e58aa2ab

- Motor del juego: contenido 246, rev 3005ec7a23 (primera copia del motor). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.

## 2026-11-28 22:40 UTC · cliente 2.0.0-20261128115509 · wiki acbb5e41d9

- Primera copia: 62 paquetes ZC y 57 CZ propios, 147 acciones, 16 guías y 6 notas de parche en la wiki.
