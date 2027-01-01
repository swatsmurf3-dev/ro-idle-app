            /*
             * O PAPEL DESTA PAGINA (D-4764) - o UNICO lugar que decide "casca ou jogo":
             *   - 'app': veio ?app= na URL (as ferramentas e o endereco antigo
             *     /api.html?app=ONLINE): o aplicativo sobe NESTE documento, como sempre;
             *   - 'quadro': esta pagina mora num iframe. A casca de producao de cima
             *     entrega a configuracao, a entrada, a carga e as bordas direto
             *     (receberQuadro); um embed de fora manda por postMessage, como antes;
             *   - 'casca': a pagina de topo que trouxe a casca (casca-de-producao.js,
             *     so o api.html a carrega) E com o interruptor 'casca' LIGADO neste
             *     aparelho (D-4776): hospeda o jogo num iframe de quadro.html, para a
             *     atualizacao recarregar so o quadro (D-4765) e o degrau 2 trocar dois
             *     quadros. Sem a casca (o arquivo nao veio) ou com o interruptor
             *     desligado, a pagina de topo sobe o ONLINE aqui mesmo, como antes da
             *     casca: nunca um jogador sem jogo.
             *
             * O INTERRUPTOR DA CASCA (D-4776) e o ULTIMO valor guardado neste aparelho
             * (localStorage), e nao uma pergunta ao servidor: decidir aqui pela rede
             * somaria uma ida e volta a TODA abertura. Sem valor guardado (primeira
             * visita, aba privada, armazenamento bloqueado) = DESLIGADO. O valor novo
             * e buscado em segundo plano, logo abaixo, para a PROXIMA carga. A forma e
             * a de src/Engine/interruptoresDoServidor.js (copia ES5: esta pagina roda
             * antes de o jogo existir); tests/ui/carregarJogoNaCasca.test.js amarra as
             * duas. Mudar o interruptor com o jogador dentro do jogo nao muda nada ate
             * ele abrir o jogo de novo.
             */
            var APP_DA_URL = new URLSearchParams(window.location.search).get('app');
            var CHAVE_DOS_INTERRUPTORES = 'ragidle:interruptores';
            function interruptoresDaResposta(d) {
                return d && typeof d === 'object' && d.v === 1 && typeof d.casca === 'boolean' && typeof d.degrau2 === 'boolean' ? d : null;
            }
            function cascaLigadaNesteAparelho() {
                try {
                    var guardado = window.localStorage.getItem(CHAVE_DOS_INTERRUPTORES);
                    var d = interruptoresDaResposta(guardado ? JSON.parse(guardado) : null);
                    return !!d && d.casca === true;
                } catch (e) {
                    return false; /* aba privada ou armazenamento bloqueado: desligada */
                }
            }
            var PAPEL_DA_PAGINA = APP_DA_URL ? 'app' : window.top !== window.self ? 'quadro' : window.RagIdleCascaDeProducao && cascaLigadaNesteAparelho() ? 'casca' : 'app';
            /*
             * O VALOR NOVO PARA A PROXIMA CARGA (D-4776): uma busca pequena em segundo
             * plano, SO na pagina de topo da producao (a que tem a casca), com prazo
             * curto e sem bloquear nada; falha, prazo ou forma desconhecida deixam o
             * valor guardado como estava. GET simples (sem cabecalho proprio): sem
             * preflight. Ela sai logo depois do Config.local.js (e la que mora o
             * endereco do balcao), em paralelo com o jogo, e nao depois: uma casca
             * quebrada que recarregasse a pagina cedo nunca deixaria o desligar chegar.
             */
            var PRAZO_DA_BUSCA_DOS_INTERRUPTORES_MS = 1500;
            function buscarOsInterruptoresParaAProximaCarga() {
                try {
                    if (window.top !== window.self || !window.RagIdleCascaDeProducao || typeof fetch !== 'function') return;
                    var base = String((window.ROConfigLocal && window.ROConfigLocal.cadastroUrl) || (window.ROConfigBase && window.ROConfigBase.cadastroUrl) || '');
                    while (base.charAt(base.length - 1) === '/') base = base.slice(0, -1);
                    var abortador = typeof AbortController === 'function' ? new AbortController() : null;
                    var prazo = setTimeout(function () {
                        try { if (abortador) abortador.abort(); } catch (e) {}
                    }, PRAZO_DA_BUSCA_DOS_INTERRUPTORES_MS);
                    var opcoes = { cache: 'no-cache', credentials: 'omit' };
                    if (abortador) opcoes.signal = abortador.signal;
                    fetch(base + '/cliente/interruptores', opcoes)
                        .then(function (r) { return r && r.ok ? r.json() : null; })
                        .then(function (d) {
                            clearTimeout(prazo);
                            if (!interruptoresDaResposta(d)) return;
                            try {
                                /* D-4858: o prazo da conexao afogada vai junto (a mesma faixa de interruptoresDoServidor.js). */
                                var afogado = typeof d.afogadoMs === 'number' && isFinite(d.afogadoMs) && d.afogadoMs >= 0 && d.afogadoMs <= 3600000 ? Math.round(d.afogadoMs) : undefined;
                                /* D-5037: o aviso de conexao lenta, que a capa le quando vence o prazo: so o LIGADO vai (o JSON omite o undefined). */
                                /* D-22141: a Prontera de Natal nasce ligada, entao so o DESLIGADO vai; sem ele aqui, a abertura apagaria o desligado que o jogo guardou. */
                                window.localStorage.setItem(CHAVE_DOS_INTERRUPTORES, JSON.stringify({ v: 1, casca: d.casca, degrau2: d.degrau2, afogadoMs: afogado, avisoLento: d.avisoLento === true ? true : undefined, pronteraDeNatal: d.pronteraDeNatal === false ? false : undefined, pacoteLeve: d.pacoteLeve === true ? true : undefined, em: Date.now() }));
                            } catch (e) {
                                /* sem armazenamento, a casca so fica desligada neste aparelho */
                            }
                        })
                        .catch(function () { clearTimeout(prazo); });
                } catch (e) {
                    /* o interruptor nunca impede o jogo de abrir */
                }
            }
            var DA_CASCA = null;
            if (PAPEL_DA_PAGINA === 'quadro') {
                try {
                    var cascaDeCima = window.parent && window.parent.RagIdleCascaDeProducao;
                    if (cascaDeCima) DA_CASCA = cascaDeCima.receberQuadro(window);
                } catch (e) {
                    DA_CASCA = null; /* casca de outra origem, ou nenhuma: o postMessage de sempre */
                }
                /* A entrada pos-cadastro (D-1379) mora na janela do JOGO, onde o
                   entradaPosCadastro.js e o GameEngine a leem e apagam. */
                if (DA_CASCA && typeof DA_CASCA.entrada === 'string') window.RAGIDLE_ENTRADA = DA_CASCA.entrada;
            }
            /*
             * O FUNIL DO PRIMEIRO ACESSO (D-2918): a carga desta pagina ganha um id
             * aleatorio AQUI, antes de o jogo baixar, e quem vai embora ANTES de o
             * jogo rodar e relatado daqui. O Online.js leva ~20 s numa rede de
             * celular (medido em 19/10 com a diag-funil-do-login-na-tela): e o
             * trecho mais longo do funil, e o unico que o jogo nao ve. Quando o
             * jogo roda, ele marca RAGIDLE_CARGA.jogo e este relato se cala. Um
             * relato so, pela rota aberta do balcao (sem conta, sem personagem).
             *
             * Com a casca (D-4764) a carga e UMA: nasce na casca, e o quadro recebe
             * o MESMO objeto (o jogo marca 'jogo' nele e o relato daqui se cala).
             * 'origem' e o relogio da casca: o jogo soma a diferenca dos dois
             * relogios as marcas, para elas continuarem contadas de quando o
             * jogador abriu a pagina.
             */
            (function () {
                if (DA_CASCA && DA_CASCA.carga) {
                    window.RAGIDLE_CARGA = DA_CASCA.carga;
                    return;
                }
                var carga = { id: '', jogo: false, relatado: false, origem: typeof performance !== 'undefined' && typeof performance.timeOrigin === 'number' ? performance.timeOrigin : 0 };
                try {
                    carga.id = window.crypto && crypto.randomUUID
                        ? crypto.randomUUID().toLowerCase()
                        : Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 12);
                } catch (e) {
                    carga.id = Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 12);
                }
                window.RAGIDLE_CARGA = carga;
                function relatar(desfecho) {
                    try {
                        if (carga.jogo || carga.relatado) return;
                        carga.relatado = true;
                        var marcas = {};
                        /* Com a casca (D-4764) o Online.js baixa no QUADRO: a medida
                           dele vem do relogio do quadro, somada a diferenca dos dois. */
                        var janelas = [{ desempenho: performance, desvio: 0 }];
                        try {
                            for (var k = 0; window.frames && k < window.frames.length; k++) {
                                var dele = window.frames[k].performance;
                                janelas.push({ desempenho: dele, desvio: Math.max(0, (dele.timeOrigin || 0) - (performance.timeOrigin || 0)) });
                            }
                        } catch (e) {
                            /* quadro de outra origem: fica a medida desta pagina */
                        }
                        for (var j = 0; j < janelas.length && marcas.bundleBaixado === undefined; j++) {
                            try {
                                var lista = janelas[j].desempenho.getEntriesByType ? janelas[j].desempenho.getEntriesByType('resource') : [];
                                /* D-4790: o jogo e o Online.js e os pedacos dele (pedacos/): baixado
                                   e quando o ULTIMO deles chegou, contado so se o Online.js chegou. */
                                var achouOJogo = false;
                                for (var i = 0; i < lista.length; i++) {
                                    var nomeDoRecurso = String(lista[i].name);
                                    var ehOJogo = nomeDoRecurso.indexOf('/Online.js') >= 0;
                                    if ((ehOJogo || nomeDoRecurso.indexOf('/pedacos/') >= 0) && lista[i].responseEnd > 0) {
                                        if (ehOJogo) achouOJogo = true;
                                        var fimDeste = Math.round(lista[i].responseEnd + janelas[j].desvio);
                                        if (!(fimDeste <= marcas.bundleBaixado)) marcas.bundleBaixado = fimDeste;
                                    }
                                }
                                if (!achouOJogo) delete marcas.bundleBaixado;
                            } catch (e) {
                                /* a medida e um bonus: sem ela o relato sai do mesmo jeito */
                            }
                        }
                        var base = String((window.ROConfigLocal && window.ROConfigLocal.cadastroUrl) || (window.ROConfigBase && window.ROConfigBase.cadastroUrl) || '');
                        while (base.charAt(base.length - 1) === '/') base = base.slice(0, -1);
                        var ua = String(navigator.userAgent || '').slice(0, 200);
                        fetch(base + '/analytics/carregamento', {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({
                                tipo: 'funil', carga: carga.id, desfecho: desfecho, marcas: marcas, antesDoJogo: true,
                                aparelho: /iphone|ipod|android|mobile/i.test(ua) ? 'celular' : 'computador', ua: ua
                            }),
                            keepalive: true
                        }).catch(function () {});
                    } catch (e) {
                        /* medir nao pode impedir o jogo de abrir */
                    }
                }
                window.addEventListener('pagehide', function () { relatar('abandonou'); });
                document.addEventListener('visibilitychange', function () {
                    if (document.visibilityState === 'hidden') relatar('oculta');
                });
            })();
            window.ROConfigLocalReady = new Promise(function(resolve) {
                var script = document.createElement('script');    
                script.src = 'Config.local.js';    
                script.onload = resolve;
                script.onerror = function() {    
                    console.log('Config.local.js not found, using defaults from Config.js');    
                    resolve();
                };    
                document.head.appendChild(script);    
            });
            function deepMerge(target, source) {    
                for (var key in source) {    
                    if (source.hasOwnProperty(key)) {    
                        if (source[key] && typeof source[key] === 'object' && !Array.isArray(source[key])) {    
                            target[key] = deepMerge(target[key] || {}, source[key]);    
                        } else {    
                            target[key] = source[key];    
                        }    
                    }    
                }    
                return target;    
            }    
    
            var APP_SCRIPTS = {    
                ONLINE: 'Online.js',    
                MAPVIEWER: 'MapViewer.js',    
                GRFVIEWER: 'GrfViewer.js',    
                MODELVIEWER: 'ModelViewer.js',    
                STRVIEWER: 'StrViewer.js',    
                GRANNYMODELVIEWER: 'GrannyModelViewer.js',    
                EFFECTVIEWER: 'EffectViewer.js'    
            };    
            var APP_IDS = { 1: 'ONLINE', 2: 'MAPVIEWER', 3: 'GRFVIEWER', 4: 'MODELVIEWER', 5: 'STRVIEWER', 6: 'GRANNYMODELVIEWER', 7: 'EFFECTVIEWER' };    
    
            /*
             * OS PEDACOS DO JOGO (D-4790) comecam a baixar JUNTO com o Online.js, e nao
             * depois: sem isto o navegador so acharia os import deles ao terminar de
             * baixar o Online.js (uma volta inteira a mais na primeira carga). Um
             * modulepreload por pedaco, SO na janela que vai rodar o jogo (o loadApp):
             * na casca que hospeda o quadro ele compilaria ~3 MB a toa. A lista e
             * escrita pelo build (os nomes por conteudo); sem ela (o dev), nada.
             */
            var PEDACOS_DO_JOGO = 'pedacos/bibliotecas-b3d91a30464cc71e.js,pedacos/conteudo-do-jogo-c864a9ee285a46de.js,pedacos/rolldown-runtime-7b284f4ad2034fe4.js,pedacos/tabelas-16953433b61be713.js';
            function preCarregarOsPedacos(scriptFile) {
                if (scriptFile !== 'Online.js' || PEDACOS_DO_JOGO.indexOf('__') === 0) return;
                try {
                    var nomes = PEDACOS_DO_JOGO.split(',');
                    for (var p = 0; p < nomes.length; p++) {
                        if (!nomes[p]) continue;
                        var link = document.createElement('link');
                        link.rel = 'modulepreload';
                        link.href = './' + nomes[p];
                        document.head.appendChild(link);
                    }
                } catch (e) {
                    /* sem o aviso antecipado, o Online.js pede os pedacos do mesmo jeito */
                }
            }

            /*
             * O CODIGO DE INDICACAO GUARDADO (21/11/2026, o B156 em producao). O
             * site guarda o ?ref= do link no cookie ri_ref de .roclassicidle.com.br
             * (e no localStorage dele), mas so o applications/pwa/index.html do
             * dev o passava ao jogo (codigoDeIndicacao): em producao (api.html +
             * quadro.html) o campo do "Criar conta" abria vazio e o Google/Discord
             * ia sem o codigo, e quem chegava pelo link de um streamer nascia sem
             * indicador. As regras sao as do RI-REF: 4 a 16 letras e numeros,
             * menos de 30 dias desde que o link foi aberto, o mais recente vence,
             * e o ?ref= da propria URL vence o guardado. Aqui so se LE (quem grava
             * e o site e a casca do dev); sem nada valido, devolve ''.
             */
            function codigoDeIndicacaoGuardado() {
                var VALIDO = /^[A-Za-z0-9]{4,16}$/, TRINTA_DIAS = 30 * 24 * 3600 * 1000, agora = Date.now(), melhor = null;
                function considerar(ref, em) {
                    em = Number(em) || 0;
                    if (!VALIDO.test(ref || '') || em <= 0 || em > agora + 60000 || agora - em >= TRINTA_DIAS) return;
                    if (!melhor || em > melhor.em) melhor = { ref: String(ref).toUpperCase(), em: em };
                }
                function lerCookie(nome) {
                    try {
                        var partes = String(document.cookie || '').split(';');
                        for (var i = 0; i < partes.length; i++) {
                            var par = partes[i].trim();
                            if (par.indexOf(nome + '=') === 0) return par.slice(nome.length + 1);
                        }
                    } catch (e) {}
                    return '';
                }
                try { considerar(window.localStorage.getItem('ri.ref'), window.localStorage.getItem('ri.ref.em')); } catch (e) {}
                considerar(lerCookie('ri_ref'), lerCookie('ri_ref_em'));
                var daUrl = '';
                try { daUrl = new URLSearchParams(window.location.search).get('ref') || ''; } catch (e) {}
                if (!daUrl) { try { daUrl = new URLSearchParams(window.top.location.search).get('ref') || ''; } catch (e) {} }
                if (VALIDO.test(daUrl)) return daUrl.toUpperCase();
                return melhor ? melhor.ref : '';
            }

            function loadApp(appName, extraConfig) {
                var scriptFile = APP_SCRIPTS[appName] || 'Online.js';
                preCarregarOsPedacos(scriptFile);
                var config = deepMerge({}, window.ROConfigBase || {});
                if (window.ROConfigLocal) { config = deepMerge(config, window.ROConfigLocal); }
                if (extraConfig) { config = deepMerge(config, extraConfig); }
                if (!config.codigoDeIndicacao) {
                    var codigoGuardado = codigoDeIndicacaoGuardado();
                    if (codigoGuardado) config.codigoDeIndicacao = codigoGuardado;
                }
                window.ROConfig = config;
                // ?v=<build> — o BUSTER DE CACHE. Os bundles tem nome fixo
                // (Online.js), entao um navegador que guardou o arquivo antigo
                // continuaria servindo ele; a query muda a URL e forca a busca.
                // Isto resgata quem JA ficou preso: o api.html e no-cache e
                // sempre rebaixa, entao o ?v novo chega mesmo a esses.
                import('./' + scriptFile + '?v=1798813981470').then(function() {
                    var preloader = document.getElementById('ro-preloader');    
                    if (preloader) { preloader.remove(); }    
                }).catch(function(err) { console.error('Failed to load app:', scriptFile, err); });    
            }    
    
            /*
             * O JOGO COMECA A BAIXAR NO DOMContentLoaded, E NAO NO 'load' (D-2918).
             * O 'load' espera TODO recurso da pagina, e o Pixel da Meta (o
             * fbevents.js e a config dele, ~270 KB, que ele insere sozinho) e o
             * icone entram nessa conta: o Online.js so comecava a baixar depois
             * deles, ~2,9 s depois de a pagina abrir numa rede de celular. O
             * Pixel continua carregando do mesmo jeito, em paralelo; so o jogo
             * deixa de esperar por ele. O resto (Config.local.js antes, o app
             * pela URL) nao mudou.
             */
            /*
             * O APP DESKTOP (fase 4, guarda-da-entrada.js): o login social veio do
             * app e o passe ja foi para ele pelo link ragidle://. Esta aba nao sobe o
             * jogo (ele gastaria tempo e memoria a toa); so diz para voltar ao app.
             */
            function mostrarAVoltaAoApp(link) {
                var deuErro = link === 'erro';
                var preCarregador = document.getElementById('ro-preloader');
                if (preCarregador && preCarregador.parentNode) preCarregador.parentNode.removeChild(preCarregador);
                var caixa = document.createElement('div');
                caixa.setAttribute('style', 'position:fixed;inset:0;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:16px;padding:24px;background:#060810;color:#e8e2d0;font:16px Segoe UI,Tahoma,sans-serif;text-align:center;z-index:100000');
                var titulo = document.createElement('p');
                titulo.textContent = deuErro
                    ? 'O login não terminou (foi cancelado ou demorou demais).'
                    : 'Login confirmado. Volte para o app do Ragnarok Classic Idle.';
                var nota = document.createElement('p');
                nota.textContent = deuErro
                    ? 'Volte para o app do Ragnarok Classic Idle e clique no botão de entrar de novo. Esta aba pode ser fechada.'
                    : 'Se o app não abriu sozinho, clique no botão. Depois, esta aba pode ser fechada.';
                nota.setAttribute('style', 'margin:0;font-size:13px;color:#b9b3a3');
                caixa.appendChild(titulo);
                if (!deuErro) {
                    /*
                     * BOTAO, NAO LINK (juiz 6, 04/12/2026): esta pagina carrega o Pixel
                     * da Meta, o TikTok e o GTM, e o Pixel anota sozinho o clique em
                     * <a href> com o destino. Num <a href="ragidle://entrar/N#usuario.passe">
                     * o clique mandava o nome da conta e o passe ainda valido para fora.
                     * O botao nao tem destino no HTML: o link so existe nesta funcao.
                     */
                    var botao = document.createElement('button');
                    botao.type = 'button';
                    botao.textContent = 'Abrir o app';
                    botao.setAttribute('style', 'cursor:pointer;border:0;color:#060810;background:#e8b84b;padding:10px 22px;border-radius:6px;font:600 16px Segoe UI,Tahoma,sans-serif');
                    botao.addEventListener('click', function () {
                        location.href = link;
                    });
                    caixa.appendChild(botao);
                }
                caixa.appendChild(nota);
                document.body.appendChild(caixa);
            }
            async function iniciarOJogo() {
                if (window.RAGIDLE_VOLTA_AO_APP) {
                    mostrarAVoltaAoApp(window.RAGIDLE_VOLTA_AO_APP);
                    return;
                }
                await window.ROConfigLocalReady;
                buscarOsInterruptoresParaAProximaCarga();
                if (PAPEL_DA_PAGINA === 'casca') {
                    /* D-4764: o jogo vai num quadro. Se a casca lancar ANTES de o
                       quadro existir, o jogo sobe aqui mesmo, como ate hoje. */
                    try {
                        var configDaCasca = deepMerge({}, window.ROConfigBase || {});
                        if (window.ROConfigLocal) { configDaCasca = deepMerge(configDaCasca, window.ROConfigLocal); }
                        window.RagIdleCascaDeProducao.hospedar(window.ROBrowser, configDaCasca, document);
                        return;
                    } catch (e) {
                        console.error('[casca] nao deu para hospedar o jogo num quadro; ele sobe nesta pagina', e);
                    }
                }
                // Sem ?app= numa pagina de topo, sobe ONLINE: o jogo abre na RAIZ de play.<dominio>
                // (antes era um remendo de texto no preparar-deploy; D-1648 o trouxe para ca).
                var appName = PAPEL_DA_PAGINA === 'quadro' ? null : APP_DA_URL || 'ONLINE';
                if (appName) {
                    loadApp(appName, null);
                } else if (DA_CASCA && DA_CASCA.config) {
                    /* O quadro da casca de producao: a configuracao veio direto, e o
                       'ready' cala a insistencia do api.js. Copia pelo JSON DESTA
                       janela: objeto do quadro, e nao da casca. */
                    var configDoQuadro = JSON.parse(JSON.stringify(DA_CASCA.config));
                    try { window.parent.postMessage('ready', window.location.origin); } catch (e) {}
                    loadApp(APP_IDS[configDoQuadro.application] || 'ONLINE', configDoQuadro);
                } else {
                    window.addEventListener('message', function onMsg(event) {    
                        if (!event.data || typeof event.data !== 'object') return;    
                        if (!event.data.application) return;    
                        window.removeEventListener('message', onMsg, false);    
                        var name = APP_IDS[event.data.application] || 'ONLINE';    
                        loadApp(name, event.data);    
                        if (event.source) { event.source.postMessage('ready', '*'); }    
                    }, false);    
                }    
            }
            if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', iniciarOJogo);
            else iniciarOJogo();
