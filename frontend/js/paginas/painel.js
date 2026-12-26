import { api } from '../api.js';
import { criarCobranca, focarItem } from '../cobranca.js';
import { formatarMoeda } from '../formato.js';
import { criar, estado, recarregarAoVoltar, regiaoComDados } from '../interface.js';

const regiao = document.getElementById('painel');

// Uma via do talão: rótulo, valor e um detalhe opcional.
function via(tipo, rotulo, valor, detalhe) {
  const texto = formatarMoeda(valor);
  // Valores a partir de R$ 100.000,00 usam uma letra menor para caber no celular.
  const tamanho = texto.length > 12 ? 'valor valor--longo' : 'valor';
  return criar('div', { class: `via via--${tipo}${tipo === 'atrasado' && valor === 0 ? ' via--zerada' : ''}` },
    criar('dt', {}, rotulo),
    criar('dd', { class: tamanho }, texto),
    detalhe && criar('dd', { class: 'detalhe' }, detalhe));
}

function desenhar({ totalAReceber, totalAtrasado, recebidoNoMes, proximasCobrancas }) {
  const vias = criar('dl', { class: 'vias' },
    via('receber', 'Você tem a receber', totalAReceber),
    via('atrasado', 'Desse total, está atrasado', totalAtrasado,
      totalAtrasado > 0
        ? criar('a', { href: 'cobrancas.html?situacao=ATRASADA' }, 'Ver atrasadas')
        : 'Nada passou do vencimento.'),
    via('recebido', 'Recebido neste mês', recebidoNoMes));

  if (proximasCobrancas.length === 0) {
    return [vias, estado({
      titulo: 'Nenhuma cobrança em aberto',
      texto: 'Anote o próximo serviço a receber e ele aparece aqui, em ordem de vencimento.',
      acao: criar('a', { class: 'botao botao--contorno', href: 'cobrancas.html' }, 'Ver todas as cobranças'),
    })];
  }
  return [vias,
    criar('div', { class: 'cabecalho' },
      criar('h2', {}, 'Próximas a receber'),
      criar('a', { class: 'botao-texto', href: 'cobrancas.html' }, 'Ver todas as cobranças')),
    criar('ul', { class: 'talao' }, ...proximasCobrancas.map((item) => criarCobranca(item, { aoMudar })))];
}

const carregar = regiaoComDados(regiao, { buscar: api.painel, desenhar });

// Os totais mudam junto com a cobrança, então busca o painel inteiro de novo.
async function aoMudar(id) {
  await carregar();
  focarItem(regiao, id);
}

recarregarAoVoltar();
carregar();
