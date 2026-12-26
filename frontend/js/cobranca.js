// Desenha uma cobrança. O painel e a lista de cobranças usam a mesma peça.
import { api } from './api.js';
import { descreverSituacao, formatarMoeda, linkDoLembrete, partesDaData } from './formato.js';
import { avisar, comBotaoOcupado, confirmar, criar, oculto, textoDoErro } from './interface.js';

/*
  aoMudar:  chamada depois de pagar, reabrir ou excluir
  aoEditar: opcional; sem ela, não aparecem "Editar" e "Excluir"
*/
export function criarCobranca(cobranca, { aoMudar, aoEditar }) {
  const { id, cliente, descricao, valor, vencimento, situacao } = cobranca;
  const { dia, mes, ano } = partesDaData(vencimento);
  // Os botões se repetem a cada item; o complemento diz ao leitor de tela de qual se trata.
  const complemento = () => oculto(`: ${descricao}, ${cliente.nome}`);
  const paga = situacao === 'PAGA';

  async function mudarPagamento(evento) {
    const botao = evento.currentTarget;
    try {
      await comBotaoOcupado(botao, 'Salvando…', () => (paga ? api.reabrir(id) : api.marcarPaga(id)));
      avisar(paga ? 'Cobrança reaberta.' : 'Cobrança marcada como paga.');
      await aoMudar(id);
    } catch (erro) {
      avisar(textoDoErro(erro), { erro: true });
    }
  }

  function excluir() {
    confirmar({
      titulo: 'Excluir cobrança?',
      texto: `“${descricao}”, de ${cliente.nome}, no valor de ${formatarMoeda(valor)}, será apagada. Não dá para desfazer.`,
      acao: 'Excluir cobrança',
      executar: () => api.excluirCobranca(id),
      aoConcluir() {
        avisar('Cobrança excluída.');
        aoMudar(id);
      },
    });
  }

  let lembrete = null;
  if (!paga && cliente.telefone) {
    lembrete = criar('a', {
      class: `botao${situacao === 'ATRASADA' ? '' : ' botao--contorno'}`,
      href: linkDoLembrete(cobranca),
      target: '_blank',
      rel: 'noopener noreferrer',
    }, 'Cobrar no WhatsApp', complemento(), oculto(' (abre em nova aba)'));
  } else if (!paga) {
    lembrete = criar('a', { class: 'botao-texto', href: `clientes.html?editar=${cliente.id}` },
      'Adicionar telefone', oculto(` de ${cliente.nome}`));
  }

  return criar('li', { class: `recibo recibo--${situacao.toLowerCase()}`, 'data-id': id, tabindex: '-1' },
    criar('p', { class: 'canhoto' },
      oculto('Vencimento: '),
      criar('span', { class: 'dia' }, dia), ' ',
      criar('span', { class: 'mes' }, mes), ' ',
      criar('span', { class: 'ano' }, ano)),
    criar('div', { class: 'recibo-corpo' },
      criar('div', { class: 'recibo-dados' },
        criar('p', { class: 'recibo-cliente' }, cliente.nome),
        criar('p', { class: 'recibo-valor' }, formatarMoeda(valor)),
        criar('p', { class: 'recibo-descricao' }, descricao),
        criar('p', { class: 'recibo-situacao' }, descreverSituacao(cobranca))),
      criar('div', { class: 'acoes' },
        lembrete,
        criar('button', { class: paga ? 'botao-texto' : 'botao botao--contorno', type: 'button', aoClicar: mudarPagamento },
          paga ? 'Reabrir' : 'Marcar como paga', complemento()),
        aoEditar && criar('button', { class: 'botao-texto', type: 'button', aoClicar: () => aoEditar(cobranca) }, 'Editar', complemento()),
        aoEditar && criar('button', { class: 'botao-texto', type: 'button', aoClicar: excluir }, 'Excluir', complemento()))));
}

// Depois de redesenhar a lista, o foco volta ao mesmo item ou, se ele saiu, à lista.
export function focarItem(regiao, id) {
  (regiao.querySelector(`[data-id="${id}"]`) ?? regiao).focus({ preventScroll: true });
}
