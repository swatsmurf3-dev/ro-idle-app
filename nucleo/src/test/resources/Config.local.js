/**
 * Config do DEPLOY PUBLICO (v0 de teste) — Rag Idle no Vercel.
 *
 * O cliente e ESTATICO e vai para o Vercel; o servidor do jogo, a ponte e os
 * assets continuam rodando na maquina do dono, expostos por Cloudflare
 * Tunnel. O navegador nunca fala TCP: ele fala WebSocket com a PONTE, e e a
 * ponte (que roda ao lado do servidor) que abre o TCP local — por isso so
 * dois enderecos precisam ser publicos.
 *
 * `address`/`port` continuam `127.0.0.1:6900` DE PROPOSITO: esse par e o
 * destino que o cliente pede A PONTE, e a ponte resolve na maquina dela.
 * Trocar por um dominio publico quebraria o caminho.
 *
 * O cadastro e pelo FORMULARIO da porta de entrada (D-542), que fala com o
 * balcao HTTP em `cadastroUrl`. O sufixo `_M`/`_F` do rAthena (D-539) continua
 * valendo no login-server por compatibilidade, mas nao e mais o caminho que se
 * ensina: o dono foi o primeiro a tentar entrar na v0, digitou o nome sem o
 * sufixo, e foi recusado.
 *
 * As URLs de tunel GRATUITO mudam a cada reinicio do `cloudflared`. Quando
 * mudarem, este arquivo e o unico lugar a ajustar — e o deploy do Vercel
 * precisa ser refeito.
 */
window.ROConfigLocal = {
	/*
	 * O BALCAO DE CADASTRO (D-542) — o formulario da porta de entrada fala com
	 * ele. Nao e config do roBrowser: e nossa, e mora aqui de proposito, para
	 * os TRES enderecos de tunel ficarem num arquivo so. Ter o do cadastro
	 * separado garantiria que um dia so dois dos tres fossem atualizados.
	 */
	cadastroUrl: 'https://api.roclassicidle.com.br',

	/*
	 * A ALAVANCA DE VOLTA DA HUD ADAPTAVEL (D-937, 05/09/2026).
	 *
	 * Trocar para `false` e publicar devolve o jogo ao layout anterior SEM
	 * rebuild e sem esperar cache: este arquivo e publicado separado e com
	 * `Cache-Control: no-cache` (applications/deploy/vercel.json). E a volta mais
	 * rapida que este pipeline tem.
	 *
	 * O que ela desliga: o `zoom` que encolhe a HUD (D-934), a janela virando
	 * painel de tela cheia (D-932) e as bordas seguras (D-936). O que ela NAO
	 * desliga, de proposito: as faixas de largura e altura (D-929/D-930), porque
	 * elas so agem em tela pequena, onde o layout anterior estava medidamente
	 * quebrado — desliga-las devolveria o defeito em vez de desfazer o conserto.
	 *
	 * So o `false` EXPLICITO desliga. Ela fica aqui em `true` para a alavanca
	 * ser visivel a quem abrir o arquivo com o jogo quebrado na mao.
	 */
	enableHudAdaptavel: true,
	remoteClient: 'https://assets.roclassicidle.com.br/',
	servers: [
		{
			display: 'Rag Idle — v0 de teste',
			desc: 'cadastre-se com _M ou _F no fim do usuario',
			address: '127.0.0.1',
			port: 6900,
			packetver: 20211103,
			renewal: true,
			version: 55,
			langtype: 12,
			packetKeys: false,
			socketProxy: 'wss://ws.roclassicidle.com.br',
			remoteClient: 'https://assets.roclassicidle.com.br/',
			worldMapSettings: { episode: 21 },
			// VAZIA de proposito: desde 28/08 o SERVIDOR manda a lista de
			// administradores em ZC_RAGIDLE_ADMINS (0x0fd0), na entrada, e ela
			// sobrescreve esta. Id cravado aqui so mudaria com redeploy e daria
			// dois conceitos de administrador discordando — era o que estava
			// acontecendo: esta lista dizia 2000000, a conta de uma prova.
			adminList: []
		}
	],
	skipIntro: true,
	skipServerList: true,
	loadLua: false,
	packetDump: false,
	development: false
};
